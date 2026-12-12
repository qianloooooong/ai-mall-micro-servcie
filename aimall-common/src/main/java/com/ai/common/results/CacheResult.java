package com.ai.common.results;

import lombok.Data;

@Data
public class CacheResult<T> {
    private final T data;

    private final boolean hit;

    private CacheResult(T data, boolean hit) {
        this.data = data;
        this.hit = hit;
    }

    public static <T> CacheResult<T> of(T data) {
        return new CacheResult<>(data, true);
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
        return hit && data != null;
    }

    public T orElse(T other) {
        return hit ? data : other;
    }
}