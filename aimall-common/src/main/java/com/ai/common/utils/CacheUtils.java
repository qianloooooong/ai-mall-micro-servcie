package com.ai.common.utils;

import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.ai.common.exception.DatabaseException;
import com.ai.common.exception.RedisException;
import com.ai.common.factory.CacheThreadFactory;
import com.ai.common.results.CacheResult;
import jakarta.annotation.PreDestroy;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static com.ai.common.constants.RedisConstants.*;
import static com.ai.common.enums.StatusCode.*;

@Slf4j
public class CacheUtils {

    private final StringRedisTemplate redisTemplate;

    private final RedissonClient redissonClient;

    private final ExecutorService cacheRebuildExecutor;

    private final ScheduledThreadPoolExecutor delayDeleteScheduler;

    public CacheUtils(StringRedisTemplate redisTemplate, RedissonClient redissonClient, String applicationName) {
        log.info("初始化CacheUtils, applicationName={}", applicationName);
        this.redisTemplate = redisTemplate;
        this.redissonClient = redissonClient;
        this.cacheRebuildExecutor = new ThreadPoolExecutor(
                5, 10,
                300, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(50),
                new CacheThreadFactory(applicationName, "redis-rebuild", false),
                new ThreadPoolExecutor.AbortPolicy()
        );
        this.delayDeleteScheduler = new ScheduledThreadPoolExecutor(
                2,
                new CacheThreadFactory(applicationName, "delay-delete", true),
                new ThreadPoolExecutor.AbortPolicy()
        );
        delayDeleteScheduler.setRemoveOnCancelPolicy(true);
        delayDeleteScheduler.scheduleWithFixedDelay(
                this::cleanupExpiredRebuildCooldowns,
                COOLDOWN_CLEANUP_INTERVAL_MS, COOLDOWN_CLEANUP_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    private static final DefaultRedisScript<Long> BUMP_VERSION_SCRIPT;

    private static final DefaultRedisScript<Long> WRITE_IF_VERSION_MATCH_SCRIPT;

    private static final DefaultRedisScript<Long> DELETE_OUTDATED_SCRIPT;

    static {
        BUMP_VERSION_SCRIPT = new DefaultRedisScript<>();
        BUMP_VERSION_SCRIPT.setResultType(Long.class);
        BUMP_VERSION_SCRIPT.setLocation(new ClassPathResource("/lua/BumpCacheVersion.lua"));

        WRITE_IF_VERSION_MATCH_SCRIPT = new DefaultRedisScript<>();
        WRITE_IF_VERSION_MATCH_SCRIPT.setResultType(Long.class);
        WRITE_IF_VERSION_MATCH_SCRIPT.setLocation(new ClassPathResource("/lua/WriteCacheIfVersionMatch.lua"));

        DELETE_OUTDATED_SCRIPT = new DefaultRedisScript<>();
        DELETE_OUTDATED_SCRIPT.setResultType(Long.class);
        DELETE_OUTDATED_SCRIPT.setLocation(new ClassPathResource("/lua/DeleteOutdatedCache.lua"));
    }

    private static final long WAIT_TIME_MS = 500L;

    private static final long COOLDOWN_MS = 5000L; // 重建逻辑过期缓存键的冷却时间

    private static final long SHORT_COOLDOWN_MS = 1000L; // 短冷却时间

    private static final long COOLDOWN_CLEANUP_INTERVAL_MS = 30000L; // 过期冷却记录清理周期

    private static final Duration MIN_JITTER = Duration.ofSeconds(3); // 抖动的最小绝对幅度

    private static final Duration MAX_JITTER = Duration.ofSeconds(600); // 抖动的最大绝对幅度

    private static final int JITTER_RATIO = 10; // 抖动幅度 10%

    private static final Duration MIN_PHYSICAL_EXPIRE = Duration.ofMinutes(10); // 物理过期时间的绝对下限

    private static final int PHYSICAL_EXPIRE_RATIO = 3; // 物理过期时间相对逻辑过期的倍率

    private static final long DELAY_DELETE_MS = 500L; // 延迟删除缓存键的延迟时间

    private static final long DELAY_DELETE_JITTER_MS = 200L; // 延迟删除缓存键的抖动时间

    private static final int DELAYED_DELETE_MAX_ATTEMPTS = 3; // 延迟删除缓存键的最大尝试次数

    private static final long WRITE_SUCCESS = 1L; // 写入成功

    private static final long DELETE_RESULT_NO_CACHE = 0L; // 缓存已不存在

    private static final long DELETE_RESULT_KEEP_NEW = 1L; // 缓存是水位抬升后的新值, 保留

    private static final long DELETE_RESULT_DELETED_OLD = 2L; // 删除旧值(或脏数据)

    private static final long DELETE_RESULT_STALE_TASK = 3L; // 存在更新的水位, 任务已过时

    private static final long DELETE_RESULT_WATERMARK_UNAVAILABLE = 4L; // 水位已过期/不可用, 保守跳过

    private final Set<String> rebuildingKeys = ConcurrentHashMap.newKeySet(); // 正在重建的缓存键集合

    private final ConcurrentMap<String, Long> rebuildCooldowns = new ConcurrentHashMap<>(); // 重建逻辑过期缓存键冷却时间记录表

    private final ConcurrentMap<String, DelayedDeleteTask> pendingDelayDeletes = new ConcurrentHashMap<>(); // 延迟删除缓存键的待处理任务记录表

    /**
     * 设置缓存并指定过期时间
     * @param cacheKey 缓存键
     * @param data 缓存数据
     * @param expire 过期时间
     * @param <T> 缓存数据类型
     */
    public <T> void set(@NonNull String cacheKey, @NonNull T data, @NonNull Duration expire) {
        this.requirePositive(expire);
        cacheKey = this.withHashTag(cacheKey);

        try {
            Long version = this.currentVersion(cacheKey);
            RedisData<T> redisData = RedisData.of(data, version);
            boolean written = this.writeEnvelopeIfVersionMatch(cacheKey, redisData, expireWithJitter(expire), version);
            if (!written) {
                log.info("写入普通缓存期间水位发生变化, 放弃写入, key={}, version={}", cacheKey, version);
            }
        } catch (RedisException e) {
            throw e;
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
    }

    /**
     * 获取缓存数据, 如果缓存不存在则执行dbFallback函数并设置缓存
     * @param cacheKey 缓存键
     * @param typeRef 缓存数据类型
     * @param dbFallback 数据库调用方法
     * @param expire 缓存过期时间
     * @return 缓存数据
     * @param <T> 返回的数据类型
     * @throws Exception 异常, 若为RedisException则调用者禁止继续抛出, 导致服务不可用
     */
    public <T> T get(@NonNull String cacheKey, @NonNull TypeReference<T> typeRef,
                     @NonNull Callable<T> dbFallback, @NonNull Duration expire) throws Exception {
        this.requirePositive(expire);
        cacheKey = this.withHashTag(cacheKey);

        CacheResult<T> first = this.queryOneFromCache(cacheKey, typeRef, false);
        if (first.hasValue()) {
            return first.getRedisData().getData();
        }
        if (!first.isMiss()) {
            return null;
        }

        String lockKey = LOCK_PREFIX + cacheKey;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;

        try {
            locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
            if (!locked) {
                log.warn("获取缓存重建锁失败, 尝试查询缓存, key={}", cacheKey);
                CacheResult<T> retry = this.queryOneFromCache(cacheKey, typeRef, false);
                if (retry.hasValue()) {
                    return retry.getRedisData().getData();
                }
                if (!retry.isMiss()) {
                    return null;
                }

                log.warn("获取缓存重建锁失败, 降级查询数据库, key={}", cacheKey);
                return this.queryOneFromDatabase(dbFallback);
            }

            CacheResult<T> second = this.queryOneFromCache(cacheKey, typeRef, false);
            if (second.hasValue()) {
                return second.getRedisData().getData();
            }
            if (!second.isMiss()) {
                return null;
            }

            Long v0 = this.currentVersion(cacheKey);
            T data = this.queryOneFromDatabase(dbFallback);
            Long v1 = this.currentVersion(cacheKey);
            if (!v1.equals(v0)) {
                log.info("同步重建普通缓存期间水位发生变化, 放弃写入缓存, key={}, v0={}, v1={}", cacheKey, v0, v1);
                return data;
            }

            if (data == null) {
                this.setNull(cacheKey, v1);
                return null;
            }

            try {
                boolean written = this.writeEnvelopeIfVersionMatch(cacheKey, RedisData.of(data, v1), this.expireWithJitter(expire), v1);
                if (!written) {
                    log.info("写入普通缓存期间水位发生变化, 放弃写入, key={}, version={}", cacheKey, v1);
                }
            } catch (Exception e) {
                log.warn("设置缓存失败, key={}, msg={}", cacheKey, e.getMessage(), e);
            }

            return data;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RedisException(GET_CACHE_LOCK_INTERRUPTED, e.getMessage(), e);
        } finally {
            releaseLock(lock, locked);
        }
    }

    /**
     * 设置缓存并指定过期时间，使用逻辑过期
     * @param cacheKey 缓存键
     * @param data 缓存数据
     * @param expire 过期时间
     * @param <T> 缓存数据类型
     */
    public <T> void setWithLogicalExpire(@NonNull String cacheKey, @NonNull T data, @NonNull Duration expire) {
        this.requirePositive(expire);
        cacheKey = this.withHashTag(cacheKey);

        try {
            Long version = this.currentVersion(cacheKey);
            RedisData<T> redisData = RedisData.ofLogicalExpire(
                    data,
                    LocalDateTime.now().plus(expireWithJitter(expire)),
                    version
            );
            boolean written = this.writeEnvelopeIfVersionMatch(cacheKey, redisData, this.physicalExpire(expire), version);
            if (!written) {
                log.info("写入逻辑过期缓存期间水位发生变化, 放弃写入, key={}, version={}", cacheKey, version);
            }
        } catch (RedisException e) {
            throw e;
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
    }

    /**
     * 获取缓存数据: 如果缓存未命中, 同步重建缓存; 如果缓存逻辑过期, 异步重建缓存
     * @param cacheKey 缓存键
      * @param typeRef 缓存数据类型
     * @param dbFallback 数据库调用方法
     * @param expire 缓存过期时间
     * @return 缓存数据
     * @param <T> 返回的数据类型
     * @throws Exception 异常, 若为RedisException则调用者禁止继续抛出, 导致服务不可用
     */
    public <T> T getWithLogicalExpire(@NonNull String cacheKey, @NonNull TypeReference<T> typeRef,
                                      @NonNull Callable<T> dbFallback, @NonNull Duration expire) throws Exception {
        this.requirePositive(expire);
        cacheKey = this.withHashTag(cacheKey);

        T oldValue;
        CacheResult<T> first = this.queryOneFromCache(cacheKey, typeRef, true);
        if (first.hasValue()) {
            RedisData<T> redisData = first.getRedisData();
            if (!redisData.logicalExpired()) {
                return redisData.getData();
            }
            oldValue = redisData.getData();
        } else if (first.isMiss()) {
            log.warn("缓存未命中, 尝试查询数据库同步重建缓存, key={}", cacheKey);
            return this.syncRebuildCache(cacheKey, typeRef, dbFallback, expire);
        } else {
            return null;
        }

        log.warn("缓存逻辑过期, 尝试查询数据库异步重建缓存, key={}", cacheKey);
        this.asyncRebuildCache(cacheKey, typeRef, dbFallback, expire);

        return oldValue;
    }

    /**
     * 删除缓存, 处于事务中时延后到afterCommit执行
     * 原子抬升水位并删除缓存键, 然后调度一次本机延迟校验兜底
     * @param cacheKey 缓存键
     */
    public void delete(@NonNull String cacheKey) {
        cacheKey = this.withHashTag(cacheKey);
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            String finalCacheKey = cacheKey;
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        deleteNowAndScheduleDelay(finalCacheKey);
                    } catch (Exception e) {
                        log.warn("事务提交后删除缓存失败, key={}, msg={}", finalCacheKey, e.getMessage(), e);
                    }
                }
            });
            return;
        }
        try {
            this.deleteNowAndScheduleDelay(cacheKey);
        } catch (Exception e) {
            log.warn("删除缓存失败, key={}, msg={}", cacheKey, e.getMessage(), e);
        }
    }

    private Long currentVersion(String cacheKey) {
        String ver;
        try {
            ver = redisTemplate.opsForValue().get(cacheKey + CACHE_VERSION_SUFFIX);
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
        if (StrUtil.isBlank(ver)) {
            return 0L;
        }
        try {
            return Long.parseLong(ver);
        } catch (NumberFormatException e) {
            throw new RedisException(REDIS_ERROR, "缓存水位值非法: key=" + cacheKey + ", ver=" + ver, e);
        }
    }

    private Long bumpVersionAndDelete(String cacheKey) {
        Long watermark;
        try {
            watermark = redisTemplate.execute(
                    BUMP_VERSION_SCRIPT,
                    List.of(cacheKey + CACHE_VERSION_SUFFIX, cacheKey),
                    String.valueOf(System.currentTimeMillis()),
                    String.valueOf(CACHE_VERSION_TTL.getSeconds())
            );
        } catch (Exception e) {
            throw new RedisException(BUMP_VERSION_FAILURE, e.getMessage(), e);
        }
        if (watermark == null || watermark <= 0L) {
            throw new RedisException(BUMP_VERSION_RETURN_ILLEGAL_VALUE, "key=" + cacheKey + ", watermark=" + watermark);
        }
        return watermark;
    }

    private <T> CacheResult<T> queryOneFromCache(String cacheKey, TypeReference<T> typeRef, boolean isLogicalExpire) {
        String json;
        try {
            json = redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
        if (StrUtil.isBlank(json)) {
            return CacheResult.miss();
        }

        RedisData<T> redisData;
        try {
            redisData = this.parseEnvelope(json, typeRef);
        } catch (Exception e) {
            log.error("缓存反序列化失败, 删除脏key={}", cacheKey, e);
            try {
                redisTemplate.delete(cacheKey);
            } catch (Exception ex) {
                log.warn("删除脏key失败, key={}", cacheKey, ex);
            }
            return CacheResult.miss();
        }

        long payloadVersion = redisData.getVersion() == null ? 0L : redisData.getVersion();
        long currentWatermark = this.currentVersion(cacheKey);
        if (payloadVersion < currentWatermark) {
            log.info("缓存版本落后于水位, 视为未命中, key={}, payloadVersion={}, watermark={}", cacheKey, payloadVersion, currentWatermark);
            return CacheResult.miss();
        }

        if (redisData.nullMarker()) {
            return CacheResult.ofNull();
        }
        if (isLogicalExpire) {
            if (redisData.getExpire() == null) {
                log.warn("缓存过期模式不匹配: 逻辑过期缓存缺少expire, key={}", cacheKey);
                return CacheResult.miss();
            }
        } else if (redisData.getExpire() != null) {
            log.warn("缓存过期模式不匹配: 普通缓存读取到逻辑过期数据, key={}", cacheKey);
            return CacheResult.miss();
        }
        return CacheResult.of(redisData);
    }

    private <T> RedisData<T> parseEnvelope(String json, TypeReference<T> typeRef) {
        JSONObject obj = JSONUtil.parseObj(json);
        if (!obj.containsKey(RedisData.IS_NULL) || !obj.containsKey(RedisData.VERSION)) {
            throw new RedisException(NOT_CACHE_ENVELOPE_STRUCT);
        }

        RedisData<T> redisData = new RedisData<>();
        Boolean isNull = obj.getBool(RedisData.IS_NULL, false);
        redisData.setVersion(obj.getLong(RedisData.VERSION, 0L));
        redisData.setIsNull(isNull);
        if (!isNull) {
            Object data = obj.get(RedisData.DATA);
            if (data == null) {
                throw new RedisException(CACHE_ENVELOPE_MISSING_DATA_FIELD);
            }
            if (typeRef != null) {
                redisData.setData(JSONUtil.toBean(JSONUtil.toJsonStr(data), typeRef, false));
            }

            Object expireObj = obj.get(RedisData.EXPIRE);
            redisData.setExpire(expireObj == null ? null : obj.getLocalDateTime(RedisData.EXPIRE, null));
        }
        return redisData;
    }

    private boolean writeEnvelopeIfVersionMatch(String cacheKey, RedisData<?> redisData, Duration expire, Long expectedVersion) {
        String json = JSONUtil.toJsonStr(redisData);
        Long result;
        try {
            result = redisTemplate.execute(
                    WRITE_IF_VERSION_MATCH_SCRIPT,
                    List.of(cacheKey, cacheKey + CACHE_VERSION_SUFFIX),
                    String.valueOf(expectedVersion),
                    json,
                    String.valueOf(expire.toSeconds())
            );
        } catch (Exception e) {
            throw new RedisException(WRITE_ENVELOPE_FAILURE, e.getMessage(), e);
        }
        return result != null && result == WRITE_SUCCESS;
    }

    private <T> T queryOneFromDatabase(Callable<T> dbFallback) throws Exception {
        T data;
        try {
            data = dbFallback.call();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DatabaseException(DATABASE_INTERRUPTED, e.getMessage(), e);
        }
        return data;
    }

    private <T> T syncRebuildCache(String cacheKey, TypeReference<T> typeRef, Callable<T> dbFallback, Duration expire) throws Exception {
        String lockKey = LOCK_PREFIX + cacheKey;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;

        try {
            locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
            if (!locked) {
                log.warn("冷启动重建获取锁失败, 尝试查询缓存, key={}", cacheKey);
                CacheResult<T> retry = this.queryOneFromCache(cacheKey, typeRef, true);
                if (retry.hasValue()) {
                    RedisData<T> redisData = retry.getRedisData();
                    if (!redisData.logicalExpired()) {
                        return redisData.getData();
                    }
                } else if (!retry.isMiss()) {
                    return null;
                }
                log.warn("缓存仍未命中, 降级查询数据库, key={}", cacheKey);
                return this.queryOneFromDatabase(dbFallback);
            }

            CacheResult<T> second = this.queryOneFromCache(cacheKey, typeRef, true);
            if (second.hasValue()) {
                RedisData<T> redisData = second.getRedisData();
                if (!redisData.logicalExpired()) {
                    return redisData.getData();
                }
            } else if (!second.isMiss()) {
                return null;
            }

            Long v0 = this.currentVersion(cacheKey);
            T data = this.queryOneFromDatabase(dbFallback);
            Long v1 = this.currentVersion(cacheKey);
            if (!v1.equals(v0)) {
                log.info("同步重建逻辑过期缓存期间水位发生变化, 放弃写入缓存, key={}, v0={}, v1={}", cacheKey, v0, v1);
                return data;
            }

            if (data != null) {
                try {
                    boolean written = this.writeEnvelopeIfVersionMatch(
                            cacheKey,
                            RedisData.ofLogicalExpire(data, LocalDateTime.now().plus(expireWithJitter(expire)), v1),
                            this.physicalExpire(expire),
                            v1
                    );
                    if (!written) {
                        log.info("同步写入逻辑过期缓存期间水位发生变化, 放弃写入, key={}, version={}", cacheKey, v1);
                    }
                } catch (Exception e) {
                    log.warn("设置缓存失败, key={}, msg={}", cacheKey, e.getMessage(), e);
                }
            } else {
                this.setNull(cacheKey, v1);
            }

            return data;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RedisException(GET_CACHE_LOCK_INTERRUPTED, e.getMessage(), e);
        } finally {
            releaseLock(lock, locked);
        }
    }

    private void setNull(String cacheKey, Long version) {
        try {
            boolean written = this.writeEnvelopeIfVersionMatch(
                    cacheKey,
                    RedisData.ofNull(version),
                    this.expireWithJitter(NULL_DATA_EXPIRE),
                    version
            );
            if (!written) {
                log.info("写入空值标记期间水位发生变化, 放弃写入, key={}, version={}", cacheKey, version);
            }
        } catch (Exception e) {
            log.warn("写入空值标记失败, key={}", cacheKey, e);
        }
    }

    private <T> void asyncRebuildCache(String cacheKey, TypeReference<T> typeRef, Callable<T> dbFallback, Duration expire) {
        if (!rebuildingKeys.add(cacheKey)) {
            return;
        }

        Long nextRebuild = rebuildCooldowns.get(cacheKey);
        if (nextRebuild != null && System.currentTimeMillis() < nextRebuild) {
            rebuildingKeys.remove(cacheKey);
            return;
        }

        try {
            cacheRebuildExecutor.execute(() -> {
                String lockKey = LOCK_PREFIX + cacheKey;
                RLock lock = null;
                boolean locked = false;
                boolean dbSuccess = false;

                try {
                    lock = redissonClient.getLock(lockKey);
                    locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
                    if (!locked) {
                        rebuildCooldowns.put(cacheKey, System.currentTimeMillis() + SHORT_COOLDOWN_MS);
                        return;
                    }

                    CacheResult<T> check = this.queryOneFromCache(cacheKey, typeRef, true);
                    if (check.hasValue()) {
                        RedisData<T> redisData = check.getRedisData();
                        if (!redisData.logicalExpired()) {
                            return;
                        }
                    } else if (!check.isMiss()) {
                        return;
                    }

                    Long v0 = this.currentVersion(cacheKey);
                    T data = this.queryOneFromDatabase(dbFallback);
                    Long v1 = this.currentVersion(cacheKey);
                    if (!v1.equals(v0)) {
                        log.info("异步重建逻辑过期缓存期间水位发生变化, 放弃写入缓存, key={}, v0={}, v1={}", cacheKey, v0, v1);
                        dbSuccess = true;
                        return;
                    }

                    if (data != null) {
                        boolean written = this.writeEnvelopeIfVersionMatch(
                                cacheKey,
                                RedisData.ofLogicalExpire(data, LocalDateTime.now().plus(expireWithJitter(expire)), v1),
                                this.physicalExpire(expire),
                                v1
                        );
                        if (!written) {
                            log.info("异步写入逻辑过期缓存期间水位发生变化, 放弃写入, key={}, version={}", cacheKey, v1);
                        }
                    } else {
                        this.setNull(cacheKey, v1);
                    }
                    dbSuccess = true;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("缓存重建任务被中断, key={}", cacheKey);
                    rebuildCooldowns.put(cacheKey, System.currentTimeMillis() + COOLDOWN_MS);
                } catch (Exception e) {
                    log.error("缓存重建失败, key={}", cacheKey, e);
                    rebuildCooldowns.put(cacheKey, System.currentTimeMillis() + COOLDOWN_MS);
                } finally {
                    releaseLock(lock, locked);
                    rebuildingKeys.remove(cacheKey);
                    if (dbSuccess) {
                        rebuildCooldowns.remove(cacheKey);
                    }
                }
            });
        } catch (RejectedExecutionException e) {
            log.warn("缓存重建任务被拒绝, 本次放弃, 交由后续请求再次触发, key={}", cacheKey);
            rebuildingKeys.remove(cacheKey);
            rebuildCooldowns.put(cacheKey, System.currentTimeMillis() + SHORT_COOLDOWN_MS);
        }
    }


    private void deleteNowAndScheduleDelay(String cacheKey) {
        rebuildCooldowns.remove(cacheKey);

        Long watermark;

        try {
            watermark = this.bumpVersionAndDelete(cacheKey);
        } catch (Exception e) {
            log.warn("原子抬升水位并删除缓存失败, 降级直接删除缓存且不调度延迟校验, key={}, msg={}", cacheKey, e.getMessage(), e);
            try {
                redisTemplate.delete(cacheKey);
            } catch (Exception ex) {
                log.warn("降级直接删除缓存失败, key={}, msg={}", cacheKey, ex.getMessage(), ex);
            }
            return;
        }

        this.scheduleNewDelayedDelete(cacheKey, watermark);
    }

    private void scheduleNewDelayedDelete(String cacheKey, Long watermark) {
        DelayedDeleteTask task = new DelayedDeleteTask(cacheKey, 1, watermark);
        AtomicReference<DelayedDeleteTask> replacedTask = new AtomicReference<>();

        DelayedDeleteTask current = pendingDelayDeletes.compute(cacheKey, (key, existing) -> {
            if (existing != null && existing.getWatermark() >= watermark) {
                return existing;
            }
            replacedTask.set(existing);
            return task;
        });

        if (current != task) {
            log.debug("已存在相同或更新水位的延迟校验任务, 跳过当前任务, key={}, watermark={}",
                    cacheKey, watermark);
            return;
        }

        DelayedDeleteTask previous = replacedTask.get();
        if (previous != null) {
            previous.cancel();
        }
        scheduleTask(task);
    }

    private void scheduleTask(DelayedDeleteTask task) {
        Integer attempt = task.getAttempt();
        String cacheKey = task.getCacheKey();
        long delayTime = DELAY_DELETE_MS * (1L << (attempt - 1)) + ThreadLocalRandom.current().nextLong(DELAY_DELETE_JITTER_MS);
        try {
            ScheduledFuture<?> future = delayDeleteScheduler.schedule(
                    () -> runDelayedDelete(task), delayTime, TimeUnit.MILLISECONDS);
            task.setFuture(future);
            if (pendingDelayDeletes.get(cacheKey) != task) {
                future.cancel(false);
            }
        } catch (RejectedExecutionException e) {
            pendingDelayDeletes.remove(cacheKey, task);
            log.warn("延迟删除任务被拒绝, 放弃本次调度, key={}, attempt={}", cacheKey, attempt);
        }
    }

    private void runDelayedDelete(DelayedDeleteTask task) {
        String cacheKey = task.getCacheKey();
        Integer attempt = task.getAttempt();
        boolean shouldRetry;
        try {
            shouldRetry = executeDelayedDelete(task);
        } catch (Throwable e) {
            log.error("延迟删除任务异常, key={}, attempt={}", cacheKey, attempt, e);
            shouldRetry = false;
        }

        AtomicBoolean rescheduled = new AtomicBoolean(false);
        boolean finalShouldRetry = shouldRetry;
        pendingDelayDeletes.computeIfPresent(cacheKey, (key, current) -> {
            if (current != task) {
                return current;
            }
            if (finalShouldRetry && attempt < DELAYED_DELETE_MAX_ATTEMPTS) {
                task.setAttempt(attempt + 1);
                rescheduled.set(true);
                return current;
            }
            return null;
        });

        if (rescheduled.get()) {
            scheduleTask(task);
        }
    }

    private boolean executeDelayedDelete(DelayedDeleteTask task) {
        String cacheKey = task.getCacheKey();
        Integer attempt = task.getAttempt();
        RLock lock = null;
        boolean locked = false;

        try {
            lock = redissonClient.getLock(LOCK_PREFIX + cacheKey);
            locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
            if (!locked) {
                if (attempt < DELAYED_DELETE_MAX_ATTEMPTS) {
                    log.warn("延迟校验未获取到重建锁, 稍后重试, key={}, attempt={}", cacheKey, attempt);
                    return true;
                }
                log.error("延迟校验重试耗尽仍未获锁, 放弃校验, key={}", cacheKey);
                return false;
            }

            if (pendingDelayDeletes.get(cacheKey) != task) {
                log.debug("延迟校验任务已被替换, 跳过执行, key={}, attempt={}", cacheKey, attempt);
                return false;
            }

            Long result = redisTemplate.execute(
                    DELETE_OUTDATED_SCRIPT,
                    List.of(cacheKey, cacheKey + CACHE_VERSION_SUFFIX),
                    String.valueOf(task.getWatermark())
            );
            long code = result == null ? DELETE_RESULT_NO_CACHE : result;
            if (code == DELETE_RESULT_DELETED_OLD) {
                log.debug("延迟校验删除旧值, key={}, watermark={}", cacheKey, task.getWatermark());
            } else if (code == DELETE_RESULT_KEEP_NEW) {
                log.debug("延迟校验保留新值, key={}, watermark={}", cacheKey, task.getWatermark());
            } else if (code == DELETE_RESULT_STALE_TASK) {
                log.info("延迟校验任务已过时(存在更新的水位), 跳过, key={}, watermark={}", cacheKey, task.getWatermark());
            } else if (code == DELETE_RESULT_WATERMARK_UNAVAILABLE) {
                log.warn("延迟校验时水位已失效, 放弃删除, key={}, watermark={}", cacheKey, task.getWatermark());
            } else if (code == DELETE_RESULT_NO_CACHE) {
                log.debug("延迟校验时缓存已不存在, key={}", cacheKey);
            } else {
                log.warn("延迟校验返回未知结果, key={}, result={}", cacheKey, result);
            }
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("延迟删除任务被中断, 放弃删除, key={}, attempt={}", cacheKey, attempt);
            return false;
        } catch (Exception e) {
            if (attempt < DELAYED_DELETE_MAX_ATTEMPTS) {
                log.warn("延迟校验缓存失败, 稍后重试, key={}, attempt={}", cacheKey, attempt, e);
                return true;
            }
            log.error("延迟校验缓存失败, 重试耗尽, key={}", cacheKey, e);
            return false;
        } finally {
            releaseLock(lock, locked);
        }
    }

    private void cleanupExpiredRebuildCooldowns() {
        try {
            long now = System.currentTimeMillis();
            rebuildCooldowns.forEach((key, expireAt) -> {
                if (expireAt == null || expireAt <= now) {
                    rebuildCooldowns.remove(key, expireAt);
                }
            });
        } catch (Exception e) {
            log.warn("清理过期重建冷却记录失败, size={}", rebuildCooldowns.size(), e);
        }
    }

    private void releaseLock(RLock lock, boolean locked) {
        try {
            if (locked) {
                lock.unlock();
            }
        } catch (Exception e) {
            log.warn("释放缓存锁失败, name={}, msg={}", lock.getName() , e.getMessage(), e);
        }
    }

    private Duration expireWithJitter(Duration baseExpire) {
        Duration base = baseExpire.dividedBy(JITTER_RATIO);
        Duration span = clamp(base);
        Duration halfBase = baseExpire.dividedBy(2);
        if (span.compareTo(halfBase) > 0) {
            span = halfBase;
        }

        long spanMillis = span.toMillis();
        if (spanMillis <= 0) {
            return baseExpire;
        }
        return baseExpire.plusMillis(ThreadLocalRandom.current().nextLong(spanMillis + 1));
    }

    private Duration clamp(Duration value) {
        if (value.compareTo(MIN_JITTER) < 0) {
            return MIN_JITTER;
        }
        if (value.compareTo(MAX_JITTER) > 0) {
            return MAX_JITTER;
        }
        return value;
    }

    private Duration physicalExpire(Duration logicalExpire) {
        Duration scaled = logicalExpire.multipliedBy(PHYSICAL_EXPIRE_RATIO);
        Duration base = scaled.compareTo(MIN_PHYSICAL_EXPIRE) > 0 ? scaled : MIN_PHYSICAL_EXPIRE;
        return expireWithJitter(base);
    }

    private void requirePositive(Duration duration) {
        if (duration == null
                || duration.isNegative()
                || duration.isZero()
                || duration.compareTo(Duration.ofSeconds(1)) < 0
        ) {
            throw new RedisException(EXPIRE_TIME_MUST_BE_GREATER_THAN_ONE_SECOND);
        }
    }

    private String withHashTag(String cacheKey) {
        return "{" + cacheKey + "}";
    }

    @PreDestroy
    public void destroy() {
        if (!pendingDelayDeletes.isEmpty()) {
            log.warn("应用关闭时存在未完成的延迟校验任务, size={}, keys={}", pendingDelayDeletes.size(), pendingDelayDeletes.keySet());
        }

        cacheRebuildExecutor.shutdown();
        delayDeleteScheduler.shutdown();
        awaitTermination(cacheRebuildExecutor, 10);

        boolean delayDeleteTerminated = awaitTermination(delayDeleteScheduler, 5);
        this.logPendingDelayedDeletes(delayDeleteTerminated ? "关闭后已清空" : "关闭后仍残留");

        rebuildingKeys.clear();
        rebuildCooldowns.clear();
        pendingDelayDeletes.clear();
    }

    private void logPendingDelayedDeletes(String phase) {
        int queueSize = delayDeleteScheduler.getQueue().size();
        if (pendingDelayDeletes.isEmpty() && queueSize == 0) {
            log.info("{}: 无待处理的延迟删除任务", phase);
            return;
        }
        log.warn("{}: 待处理延迟删除任务数={}, scheduler队列大小={}", phase, pendingDelayDeletes.size(), queueSize);
        pendingDelayDeletes.forEach((key, task) -> {
            ScheduledFuture<?> future = task.getFuture();
            log.warn("  [延迟删除] key={}, attempt={}, futureDone={}, futureCancelled={}",
                    key, task.getAttempt(),
                    future == null ? null : future.isDone(),
                    future == null ? null : future.isCancelled());
        });
    }

    private boolean awaitTermination(ExecutorService executor, long timeoutSeconds) {
        try {
            if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
                executor.shutdownNow();
                return false;
            }
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
            return false;
        }
    }
}
