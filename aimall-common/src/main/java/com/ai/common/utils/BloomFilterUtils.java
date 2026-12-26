package com.ai.common.utils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static com.ai.common.constants.RedisConstants.LOCK_PREFIX;
import static com.ai.common.constants.RedisConstants.REBUILD_SUFFIX;

@Slf4j
@RequiredArgsConstructor
public class BloomFilterUtils {

    private final StringRedisTemplate redisTemplate;

    private final RedissonClient redissonClient;

    private static final DefaultRedisScript<Long> RENAME_SCRIPT;

    public static final int BATCH_SIZE = 5000;

    private static final Long SWAP_SUCCESS = 1L;

    private static final Long SWAP_NOT_INITIALIZED = 0L;

    private static final Long SWAP_FAILED = -1L;

    private static final Long SWAP_ROLLED_BACK = -2L;

    private static final Long SWAP_ROLLBACK_FAILED = -3L;

    static {
        RENAME_SCRIPT = new DefaultRedisScript<>();
        RENAME_SCRIPT.setResultType(Long.class);
        RENAME_SCRIPT.setLocation(new ClassPathResource("lua/renameBloomFilter.lua"));
    }

    public <T> void rebuild(String rawKey, Consumer<RBloomFilter<T>> warmUpAction, String desc, long capacity, double falseProbability) {
        String rebuildKey = rawKey + REBUILD_SUFFIX;
        RLock lock = redissonClient.getLock(LOCK_PREFIX + rawKey);
        boolean locked = false;
        boolean swapped = false;

        try {
            locked = lock.tryLock();
            if (!locked) {
                log.warn("获取布隆过滤器{}重建锁失败, 跳过本次重建, key={}", desc, rawKey);
                return;
            }

            RBloomFilter<T> filter = redissonClient.getBloomFilter(rebuildKey);
            filter.delete();

            if (!filter.tryInit(capacity, falseProbability)) {
                log.error("初始化临时布隆过滤器{}失败, 放弃本次重建, key={}", desc, rebuildKey);
                return;
            }

            warmUpAction.accept(filter);

            Long result = redisTemplate.execute(RENAME_SCRIPT, List.of(
                    rawKey,
                    configKey(rawKey),
                    rebuildKey,
                    configKey(rebuildKey)
            ));

            if (SWAP_SUCCESS.equals(result)) {
                swapped = true;
                log.info("布隆过滤器{}重建成功, key={}", desc, rawKey);
            } else if (SWAP_NOT_INITIALIZED.equals(result)) {
                log.error("临时布隆过滤器{}未初始化, 放弃切换, key={}", desc, rebuildKey);
            } else if (SWAP_FAILED.equals(result)) {
                log.error("布隆过滤器{}原子切换失败已回滚, key={}", desc, rawKey);
            } else if (SWAP_ROLLED_BACK.equals(result)) {
                log.error("布隆过滤器{}原子切换失败, 已回滚到旧位图, key={}", desc, rawKey);
            } else if (SWAP_ROLLBACK_FAILED.equals(result)) {
                log.error("布隆过滤器{}原子切换失败且回滚失败, 需人工检查, key={}, bakKey={}", desc, rawKey, rawKey + ":bak");
            } else {
                log.error("布隆过滤器{}切换返回未知结果, key={}, result={}", desc, rawKey, result);
            }
        } catch (Exception e) {
            log.error("重建布隆过滤器{}失败, 保留原过滤器, key={}", desc, rawKey, e);
        } finally {
            if (locked && !swapped) {
                cleanupRebuild(rebuildKey, desc);
            }
            releaseLock(locked, lock);
        }
    }

    private static String configKey(String filterKey) {
        return filterKey + ":config";
    }

    private void cleanupRebuild(String rebuildKey, String desc) {
        try {
            redissonClient.getBloomFilter(rebuildKey).delete();
        } catch (Exception e) {
            log.warn("清理临时布隆过滤器{}失败, key={}", desc, rebuildKey, e);
        }
    }

    private void releaseLock(boolean locked, RLock lock) {
        try {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        } catch (Exception e) {
            log.warn("释放布隆过滤器重建锁失败, name={}, msg={}", lock.getName(), e.getMessage(), e);
        }
    }

    public <T, E> void warmUp(RBloomFilter<E> filter,
                              String filterName,
                              Function<Long, List<T>> batchLoader,
                              Function<T, Long> idGetter,
                              Function<T, E> valueGetter)
    {
        long total = 0;
        long lastId = 0;

        while (true) {
            List<T> batch = batchLoader.apply(lastId);
            if (batch.isEmpty()) {
                break;
            }
            lastId = idGetter.apply(batch.get(batch.size() - 1));
            total += batch.size();

            List<E> values = batch.stream().map(valueGetter).toList();
            filter.add(values);
        }

        log.info("布隆过滤器{}预热完成，共{}个元素", filterName, total);
    }
}
