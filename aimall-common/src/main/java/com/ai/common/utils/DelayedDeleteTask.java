package com.ai.common.utils;

import lombok.Getter;
import lombok.Setter;

import java.util.concurrent.ScheduledFuture;

@Getter
@Setter
public final class DelayedDeleteTask {
    private final String cacheKey;
    private int attempt;
    private volatile ScheduledFuture<?> future;

    DelayedDeleteTask(String cacheKey, int attempt) {
        this.cacheKey = cacheKey;
        this.attempt = attempt;
    }
}