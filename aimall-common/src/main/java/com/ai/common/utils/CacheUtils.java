package com.ai.common.utils;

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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.ai.common.constants.RedisConstants.*;
import static com.ai.common.enums.StatusCode.*;

// TODO 水位线方案 避免重建出旧值 误删新值/慢重建旧值残留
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
        String json = JSONUtil.toJsonStr(data);
        try {
            redisTemplate.opsForValue().set(cacheKey, json, expireWithJitter(expire));
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
    }

    /**
     * 获取缓存数据, 如果缓存不存在则执行dbFallback函数并设置缓存
     * @param cacheKey 缓存键
     * @param clazz 缓存数据类型
     * @param dbFallback 数据库调用方法
     * @param expire 缓存过期时间
     * @return 缓存数据
     * @param <T> 返回的数据类型
     * @throws Exception 异常, 若为RedisException则调用者禁止继续抛出, 导致服务不可用
     */
    public <T> T get(@NonNull String cacheKey, @NonNull Class<T> clazz,
                     @NonNull Callable<T> dbFallback, @NonNull Duration expire) throws Exception {

        CacheResult<T> first = queryOneFromCache(cacheKey, clazz);
        if (!first.isMiss()) {
            return first.getData();
        }

        String lockKey = LOCK_PREFIX + cacheKey;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;

        try {
            locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
            if (!locked) {
                log.warn("获取缓存重建锁失败, 尝试查询缓存, key={}", cacheKey);
                CacheResult<T> retry = queryOneFromCache(cacheKey, clazz);
                if (!retry.isMiss()) {
                    return retry.getData();
                }

                log.warn("获取缓存重建锁失败, 降级查询数据库, key={}", cacheKey);
                return queryOneFromDatabase(dbFallback);
            }

            CacheResult<T> second = queryOneFromCache(cacheKey, clazz);
            if (!second.isMiss()) {
                return second.getData();
            }

            T data = queryOneFromDatabase(dbFallback);

            if (data == null) {
                setNull(cacheKey);
                return null;
            }

            try {
                this.set(cacheKey, data, expireWithJitter(expire));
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
        RedisData<T> redisData = new RedisData<>(data, LocalDateTime.now().plus(expireWithJitter(expire)));
        String json = JSONUtil.toJsonStr(redisData);
        try {
            redisTemplate.opsForValue().set(cacheKey, json, physicalExpire(expire));
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
    }

    /**
     * 获取缓存数据: 如果缓存未命中, 同步重建缓存; 如果缓存逻辑过期, 异步重建缓存
     * @param cacheKey 缓存键
     * @param clazz 缓存数据类型
     * @param dbFallback 数据库调用方法
     * @param expire 缓存过期时间
     * @return 缓存数据
     * @param <T> 返回的数据类型
     * @throws Exception 异常, 若为RedisException则调用者禁止继续抛出, 导致服务不可用
     */
    public <T> T getWithLogicalExpire(@NonNull String cacheKey, @NonNull Class<T> clazz,
                                      @NonNull Callable<T> dbFallback, @NonNull Duration expire) throws Exception {
        T oldValue;
        CacheResult<RedisData<T>> first = queryOneFromCacheWithLogicalExpire(cacheKey, clazz);
        if (first.hasValue()) {
            RedisData<T> redisData = first.getData();
            if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                return redisData.getData();
            }
            oldValue = redisData.getData();
        } else if (first.isMiss()) {
            log.warn("缓存未命中, 尝试查询数据库同步重建缓存, key={}", cacheKey);
            return syncRebuildCache(cacheKey, clazz, dbFallback, expire);
        } else {
            return null;
        }

        log.warn("缓存逻辑过期, 尝试查询数据库异步重建缓存, key={}", cacheKey);
        asyncRebuildCache(cacheKey, clazz, dbFallback, expire);

        return oldValue;
    }

    /**
     * 删除缓存, 处于事务中时延后到afterCommit执行; 先同步删除一次, 再异步延迟删除一次兜底
     * @param cacheKey 缓存键
     */
    public void delete(@NonNull String cacheKey) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        deleteNowAndScheduleDelay(cacheKey);
                    } catch (Exception e) {
                        log.warn("事务提交后删除缓存失败, 交由延迟删除重试, key={}, msg={}", cacheKey, e.getMessage(), e);
                    }
                }
            });
            return;
        }
        try {
            deleteNowAndScheduleDelay(cacheKey);
        } catch (Exception e) {
            log.warn("删除缓存失败, 交由延迟删除重试, key={}, msg={}", cacheKey, e.getMessage(), e);
        }
    }

    private <T> CacheResult<RedisData<T>> queryOneFromCacheWithLogicalExpire(String cacheKey, Class<T> clazz) {
        String json;
        try {
            json = redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
        if (StrUtil.isBlank(json)) {
            return CacheResult.miss();
        }
        if (NULL_DATA.equals(json)) {
            return CacheResult.ofNull();
        }
        try {
            JSONObject obj = JSONUtil.parseObj(json);
            RedisData<T> redisData = new RedisData<>();
            redisData.setExpire(obj.getLocalDateTime("expire", LocalDateTime.MIN));
            redisData.setData(JSONUtil.toBean(JSONUtil.toJsonStr(obj.get("data")), clazz));
            return CacheResult.of(redisData);
        } catch (Exception e) {
            log.error("缓存反序列化失败, 删除脏key={}", cacheKey, e);
            try {
                redisTemplate.delete(cacheKey);
            } catch (Exception ex) {
                log.warn("删除脏key失败, key={}", cacheKey, ex);
            }
            return CacheResult.miss();
        }
    }

    private <T> CacheResult<T> queryOneFromCache(String cacheKey, Class<T> clazz) {
        String json;
        try {
            json = redisTemplate.opsForValue().get(cacheKey);
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
        if (NULL_DATA.equals(json)) {
            return CacheResult.ofNull();
        }
        if (StrUtil.isBlank(json)) {
            return CacheResult.miss();
        }
        try {
            return CacheResult.of(JSONUtil.toBean(json, clazz));
        } catch (Exception e) {
            log.error("缓存反序列化失败, 删除脏key={}", cacheKey, e);
            try {
                redisTemplate.delete(cacheKey);
            } catch (Exception ex) {
                log.warn("删除脏key失败, key={}", cacheKey, ex);
            }
            return CacheResult.miss();
        }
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

    private <T> T syncRebuildCache(String cacheKey, Class<T> clazz, Callable<T> dbFallback, Duration duration) throws Exception {
        String lockKey = LOCK_PREFIX + cacheKey;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;

        try {
            locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
            if (!locked) {
                log.warn("冷启动重建获取锁失败, 尝试查询缓存, key={}", cacheKey);
                CacheResult<RedisData<T>> retry = queryOneFromCacheWithLogicalExpire(cacheKey, clazz);
                if (retry.hasValue()) {
                    RedisData<T> redisData = retry.getData();
                    if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                        return redisData.getData();
                    }
                } else if (!retry.isMiss()) {
                    return null;
                }
                log.warn("缓存仍未命中, 降级查询数据库, key={}", cacheKey);
                return queryOneFromDatabase(dbFallback);
            }

            CacheResult<RedisData<T>> second = queryOneFromCacheWithLogicalExpire(cacheKey, clazz);
            if (second.hasValue()) {
                RedisData<T> redisData = second.getData();
                if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                    return redisData.getData();
                }
            } else if (!second.isMiss()) {
                return null;
            }

            T data = queryOneFromDatabase(dbFallback);
            if (data != null) {
                try {
                    this.setWithLogicalExpire(cacheKey, data, duration);
                } catch (Exception e) {
                    log.warn("设置缓存失败, key={}, msg={}", cacheKey, e.getMessage(), e);
                }
            } else {
                this.setNull(cacheKey);
            }

            return data;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RedisException(GET_CACHE_LOCK_INTERRUPTED, e.getMessage(), e);
        } finally {
            releaseLock(lock, locked);
        }
    }

    private void setNull(String cacheKey) {
        try {
            redisTemplate.opsForValue().set(cacheKey, NULL_DATA, expireWithJitter(NULL_DATA_EXPIRE));
        } catch (Exception e) {
            log.warn("写入空值标记失败, key={}", cacheKey, e);
        }
    }

    private <T> void asyncRebuildCache(String cacheKey, Class<T> clazz, Callable<T> dbFallback, Duration duration) {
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
                RLock lock = redissonClient.getLock(lockKey);
                boolean locked = false;
                boolean dbSuccess = false;

                try {
                    locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
                    if (!locked) {
                        rebuildCooldowns.put(cacheKey, System.currentTimeMillis() + SHORT_COOLDOWN_MS);
                        return;
                    }

                    CacheResult<RedisData<T>> check = queryOneFromCacheWithLogicalExpire(cacheKey, clazz);
                    if (check.hasValue()) {
                        RedisData<T> redisData = check.getData();
                        if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                            return;
                        }
                    } else if (!check.isMiss()) {
                        return;
                    }

                    T data = queryOneFromDatabase(dbFallback);
                    if (data != null) {
                        setWithLogicalExpire(cacheKey, data, duration);
                    } else {
                        setNull(cacheKey);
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
        try {
            redisTemplate.delete(cacheKey);
        } catch (Exception e) {
            throw new RedisException(REDIS_DELETE_KEY_FAILURE, "cacheKey=" + cacheKey + ", msg=" + e.getMessage(), e);
        } finally {
            scheduleNewDelayedDelete(cacheKey);
        }
    }

    private void scheduleNewDelayedDelete(String cacheKey) {
        DelayedDeleteTask task = new DelayedDeleteTask(cacheKey, 1);
        DelayedDeleteTask prev = pendingDelayDeletes.put(cacheKey, task);
        if (prev != null && prev.getFuture() != null) {
            prev.getFuture().cancel(false);
        }
        scheduleTask(task);
    }

    private void scheduleTask(DelayedDeleteTask task) {
        long delayTime = DELAY_DELETE_MS * task.getAttempt() + ThreadLocalRandom.current().nextLong(DELAY_DELETE_JITTER_MS);
        try {
            ScheduledFuture<?> future = delayDeleteScheduler.schedule(
                    () -> runDelayedDelete(task), delayTime, TimeUnit.MILLISECONDS);
            task.setFuture(future);
            if (pendingDelayDeletes.get(task.getCacheKey()) != task) {
                future.cancel(false);
            }
        } catch (RejectedExecutionException e) {
            pendingDelayDeletes.remove(task.getCacheKey(), task);
            log.warn("延迟删除任务被拒绝, 放弃本次调度, key={}, attempt={}", task.getCacheKey(), task.getAttempt());
        }
    }

    private void runDelayedDelete(DelayedDeleteTask task) {
        boolean shouldRetry;
        try {
            shouldRetry = executeDelayedDelete(task.getCacheKey(), task.getAttempt());
        } catch (Throwable e) {
            log.error("延迟删除任务异常, key={}, attempt={}", task.getCacheKey(), task.getAttempt(), e);
            shouldRetry = false;
        }

        AtomicBoolean rescheduled = new AtomicBoolean(false);
        boolean finalShouldRetry = shouldRetry;
        pendingDelayDeletes.computeIfPresent(task.getCacheKey(), (key, current) -> {
            if (current != task) {
                return current;
            }
            if (finalShouldRetry && task.getAttempt() < DELAYED_DELETE_MAX_ATTEMPTS) {
                task.setAttempt(task.getAttempt() + 1);
                rescheduled.set(true);
                return current;
            }
            return null;
        });

        if (rescheduled.get()) {
            scheduleTask(task);
        }
    }

    private boolean executeDelayedDelete(String cacheKey, int attempt) {
        RLock lock = redissonClient.getLock(LOCK_PREFIX + cacheKey);
        boolean locked = false;

        try {
            locked = lock.tryLock(WAIT_TIME_MS, TimeUnit.MILLISECONDS);
            if (!locked) {
                if (attempt < DELAYED_DELETE_MAX_ATTEMPTS) {
                    log.warn("延迟删除未获取到重建锁, 稍后重试, key={}, attempt={}", cacheKey, attempt);
                    return true;
                }
                log.error("延迟删除重试耗尽仍未获锁, 放弃删除, key={}", cacheKey);
                return false;
            }

            redisTemplate.delete(cacheKey);
            log.debug("延迟删除成功, key={}", cacheKey);
            return false; // 删除成功，不再重试
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("延迟删除任务被中断, 放弃删除, key={}, attempt={}", cacheKey, attempt);
            return false;
        } catch (Exception e) {
            if (attempt < DELAYED_DELETE_MAX_ATTEMPTS) {
                log.warn("延迟删除缓存失败, 稍后重试, key={}, attempt={}", cacheKey, attempt, e);
                return true;
            }
            log.error("延迟删除缓存失败, 重试耗尽, key={}", cacheKey, e);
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
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        } catch (Exception e) {
            log.warn("释放缓存锁失败, name={}, msg={}", lock.getName() , e.getMessage(), e);
        }
    }

    private Duration expireWithJitter(Duration baseExpire) {
        requirePositive(baseExpire);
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
        requirePositive(logicalExpire);
        Duration scaled = logicalExpire.multipliedBy(PHYSICAL_EXPIRE_RATIO);
        Duration base = scaled.compareTo(MIN_PHYSICAL_EXPIRE) > 0 ? scaled : MIN_PHYSICAL_EXPIRE;
        return expireWithJitter(base);
    }

    private void requirePositive(Duration duration) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            throw new RedisException(EXPIRE_TIME_MUST_BE_POSITIVE);
        }
    }

    @PreDestroy
    public void destroy() {
        cacheRebuildExecutor.shutdown();
        delayDeleteScheduler.shutdown();
        awaitTermination(cacheRebuildExecutor, 10);
        awaitTermination(delayDeleteScheduler, 5);

        rebuildingKeys.clear();
        rebuildCooldowns.clear();
        pendingDelayDeletes.clear();
    }

    private void awaitTermination(ExecutorService executor, long timeoutSeconds) {
        try {
            if (!executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }
}
