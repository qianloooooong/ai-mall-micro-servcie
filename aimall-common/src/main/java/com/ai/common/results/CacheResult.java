package com.ai.common.results;

import com.ai.common.utils.RedisData;
import lombok.Data;

@Data
public class CacheResult<T> {
    private final RedisData<T> redisData;

    private final boolean hit;

    private CacheResult(RedisData<T> redisData, boolean hit) {
        this.redisData = redisData;
        this.hit = hit;
    }

    public static <T> CacheResult<T> of(RedisData<T> redisData) {
        return new CacheResult<>(redisData, true);
    }

    public static <T> CacheResult<T> ofNull() {
        return new CacheResult<>(null, true);
    }

    public static <T> CacheResult<T> miss() {
        return new CacheResult<>(null, false);
    }

    public boolean isMiss() {
        return !hit;
    }

    public boolean hasValue() {
        return hit && redisData != null;
    }
}