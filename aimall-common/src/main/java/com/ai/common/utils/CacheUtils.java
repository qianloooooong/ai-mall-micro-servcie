package com.ai.common.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.ai.common.exception.DatabaseException;
import com.ai.common.exception.RedisException;
import com.ai.common.factory.CacheRebuildThreadFactory;
import com.ai.common.results.CacheResult;
import jakarta.annotation.PreDestroy;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.concurrent.*;

import static com.ai.common.constants.RedisConstants.*;
import static com.ai.common.enums.StatusCode.*;

@Slf4j
public class CacheUtils {

    private final StringRedisTemplate redisTemplate;

    private final RedissonClient redissonClient;

    private final ExecutorService cacheRebuildExecutor;

    public CacheUtils(StringRedisTemplate redisTemplate, RedissonClient redissonClient, String applicationName) {
        log.info("初始化CacheUtils, applicationName={}", applicationName);
        this.redisTemplate = redisTemplate;
        this.redissonClient = redissonClient;
        this.cacheRebuildExecutor = new ThreadPoolExecutor(
                5, 10,
                300, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(50),
                new CacheRebuildThreadFactory(applicationName),
                new ThreadPoolExecutor.AbortPolicy()
        );
    }

    private static final long COOLDOWN_MS = 5000L;

    private final Set<String> rebuildingKeys = ConcurrentHashMap.newKeySet();

    private final ConcurrentMap<String, Long> rebuildCooldowns = new ConcurrentHashMap<>();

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
            redisTemplate.opsForValue().set(cacheKey, json, expire);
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
     * @throws Exception 异常, 若为RedisException则调用者禁止继续抛出, 导致服务不可用，可选择降级执行dbFallback
     */
    public <T> T get(@NonNull String cacheKey, @NonNull Class<T> clazz,
                     @NonNull Callable<T> dbFallback, @NonNull Duration expire) throws Exception {

        CacheResult<T> first = getOneFromCache(cacheKey, clazz);
        if (!first.isMiss()) {
            return first.getData();
        }

        String lockKey = LOCK_PREFIX + cacheKey;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;

        try {
            locked = lock.tryLock();
            if (!locked) {
                log.warn("获取缓存重建锁失败, 尝试查询缓存, key={}", cacheKey);
                CacheResult<T> retry = getOneFromCache(cacheKey, clazz);
                if (!retry.isMiss()) {
                    return retry.getData();
                }

                log.warn("获取缓存重建锁失败, 降级查询数据库, key={}", cacheKey);
                T data = getOneFromDatabase(dbFallback);

                if (data == null) {
                    setNullIfAbsent(cacheKey);
                }
                return data;
            }

            CacheResult<T> second = getOneFromCache(cacheKey, clazz);
            if (!second.isMiss()) {
                return second.getData();
            }

            T data = getOneFromDatabase(dbFallback);

            if (data == null) {
                setNullIfAbsent(cacheKey);
                return null;
            }

            this.set(cacheKey, data, expireWithJitter(expire));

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
     * @param duration 过期时间
     * @param <T> 缓存数据类型
     */
    public <T> void setWithLogicalExpire(@NonNull String cacheKey, @NonNull T data, @NonNull Duration duration) {
        RedisData<T> redisData = new RedisData<>(data, LocalDateTime.now().plus(expireWithJitter(duration)));
        String json = JSONUtil.toJsonStr(redisData);
        try {
            redisTemplate.opsForValue().set(cacheKey, json, physicalExpire(duration));
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
    }

    /**
     * 获取缓存数据: 如果缓存未命中, 同步重建缓存; 如果缓存逻辑过期, 异步重建缓存
     * @param cacheKey 缓存键
     * @param clazz 缓存数据类型
     * @param dbFallback 数据库调用方法
     * @param duration 缓存过期时间
     * @return 缓存数据
     * @param <T> 返回的数据类型
     * @throws Exception 异常, 若为RedisException则调用者禁止继续抛出, 导致服务不可用，可选择降级执行dbFallback
     */
    public <T> T getWithLogicalExpire(@NonNull String cacheKey, @NonNull Class<T> clazz,
                                      @NonNull Callable<T> dbFallback, @NonNull Duration duration) throws Exception {
        T oldValue = null;
        CacheResult<RedisData<T>> first = getOneFromCacheWithLogicalExpire(cacheKey, clazz);
        if (first.hasValue()) {
            RedisData<T> redisData = first.getData();
            if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                return redisData.getData();
            }
            oldValue = redisData.getData();
        } else if (first.isMiss()) {
            log.warn("缓存未命中, 尝试查询数据库同步重建缓存, key={}", cacheKey);
            return syncRebuildCache(cacheKey, clazz, dbFallback, duration);
        } else {
            return null;
        }

        log.warn("缓存逻辑过期, 尝试查询数据库异步重建缓存, key={}", cacheKey);
        asyncRebuildCache(cacheKey, clazz, dbFallback, duration);

        return oldValue;
    }

    /**
     * 删除缓存
     * @param cacheKey 缓存键
     */
    public void delete(String cacheKey) {
        try {
            redisTemplate.delete(cacheKey);
        } catch (Exception e) {
            throw new RedisException(REDIS_ERROR, e.getMessage(), e);
        }
    }

    private <T> CacheResult<RedisData<T>> getOneFromCacheWithLogicalExpire(String cacheKey, Class<T> clazz) {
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

    private <T> T syncRebuildCache(String cacheKey, Class<T> clazz, Callable<T> dbFallback, Duration duration) throws Exception {
        String lockKey = LOCK_PREFIX + cacheKey;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked = false;

        try {
            locked = lock.tryLock();
            if (!locked) {
                log.warn("冷启动重建获取锁失败, 降级查询数据库, key={}", cacheKey);
                CacheResult<RedisData<T>> retry = getOneFromCacheWithLogicalExpire(cacheKey, clazz);
                if (retry.hasValue()
                        && retry.getData().getExpire().isAfter(LocalDateTime.now())) {
                    return retry.getData().getData();
                }
                log.warn("缓存仍未命中, 降级查询数据库, key={}", cacheKey);
                return getOneFromDatabase(dbFallback);
            }

            CacheResult<RedisData<T>> second = getOneFromCacheWithLogicalExpire(cacheKey, clazz);
            if (second.hasValue()) {
                RedisData<T> redisData = second.getData();
                if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                    return redisData.getData();
                }
            } else if (!second.isMiss()) {
                return null;
            }

            T data = getOneFromDatabase(dbFallback);
            if (data != null) {
                this.setWithLogicalExpire(cacheKey, data, duration);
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

        Long lastFail = rebuildCooldowns.get(cacheKey);
        if (lastFail != null && System.currentTimeMillis() - lastFail < COOLDOWN_MS) {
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
                    locked = lock.tryLock();
                    if (!locked) {
                        return;
                    }

                    CacheResult<RedisData<T>> check = getOneFromCacheWithLogicalExpire(cacheKey, clazz);
                    if (check.hasValue()) {
                        RedisData<T> redisData = check.getData();
                        if (redisData.getExpire().isAfter(LocalDateTime.now())) {
                            return;
                        }
                    } else if (!check.isMiss()) {
                        return;
                    }

                    T data = getOneFromDatabase(dbFallback);
                    dbSuccess = true;
                    if (data != null) {
                        setWithLogicalExpire(cacheKey, data, duration);
                        rebuildingKeys.remove(cacheKey);
                    } else {
                        setNull(cacheKey);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("缓存重建任务被中断, key={}", cacheKey);
                    rebuildCooldowns.put(cacheKey, System.currentTimeMillis());
                } catch (Exception e) {
                    log.error("缓存重建失败, key={}", cacheKey, e);
                    if (!dbSuccess) {
                        rebuildCooldowns.put(cacheKey, System.currentTimeMillis());
                    }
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
        }
    }

    private <T> CacheResult<T> getOneFromCache(String cacheKey, Class<T> clazz) {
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

    private <T> T getOneFromDatabase(Callable<T> dbFallback) throws Exception {
        T data;
        try {
            data = dbFallback.call();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new DatabaseException(DATABASE_INTERRUPTED, e.getMessage(), e);
        }
        return data;
    }

    private void setNullIfAbsent(String cacheKey) {
        try {
            redisTemplate.opsForValue().setIfAbsent(cacheKey, NULL_DATA, expireWithJitter(NULL_DATA_EXPIRE));
        } catch (Exception e) {
            log.warn("写入空值标记失败, key={}", cacheKey, e);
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

    private static final Duration MIN_JITTER = Duration.ofSeconds(3); // 抖动的最小绝对幅度
    private static final Duration MAX_JITTER = Duration.ofSeconds(600); // 抖动的最大绝对幅度
    private static final int JITTER_RATIO = 10; // 抖动幅度 = base / 10

    private static final Duration MIN_PHYSICAL_EXPIRE = Duration.ofMinutes(10); // 物理过期时间的绝对下限
    private static final int PHYSICAL_EXPIRE_RATIO = 3; // 物理过期时间相对逻辑过期的倍率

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
        try {
            if (!cacheRebuildExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                cacheRebuildExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cacheRebuildExecutor.shutdownNow();
        }
    }
}
