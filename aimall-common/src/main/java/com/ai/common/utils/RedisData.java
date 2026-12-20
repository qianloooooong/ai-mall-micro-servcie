package com.ai.common.utils;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.NonNull;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RedisData<T> {
    private T data;
    private LocalDateTime expire;
    private Boolean isNull;
    private Long version;

    public static final String DATA = "data";
    public static final String EXPIRE = "expire";
    public static final String IS_NULL = "isNull";
    public static final String VERSION = "version";

    public static <T> RedisData<T> of(@NonNull T data, @NonNull Long version) {
        return new RedisData<>(data, null, false, version);
    }

    public static <T> RedisData<T> ofLogicalExpire(@NonNull T data, @NonNull LocalDateTime expire, @NonNull Long version) {
        return new RedisData<>(data, expire, false, version);
    }
    public static <T> RedisData<T> ofNull(@NonNull Long version) {
        return new RedisData<>(null, null, true, version);
    }

    public boolean nullMarker() {
        return Boolean.TRUE.equals(this.isNull);
    }

    public boolean logicalExpired() {
        return null != this.expire && LocalDateTime.now().isAfter(this.expire);
    }
}
