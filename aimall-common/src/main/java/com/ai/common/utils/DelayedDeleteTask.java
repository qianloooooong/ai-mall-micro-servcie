package com.ai.common.utils;

import lombok.Getter;
import lombok.Setter;

import java.util.concurrent.ScheduledFuture;

@Getter
@Setter
public final class DelayedDeleteTask {
    private String cacheKey;
    private Integer attempt;
    private volatile ScheduledFuture<?> future;
    private Long watermark;

    DelayedDeleteTask(String cacheKey, Integer attempt, Long watermark) {
        this.cacheKey = cacheKey;
        this.attempt = attempt;
        this.watermark = watermark;
    }

    public void cancel() {
        if (this.future != null) {
            this.future.cancel(false);
        }
    }
}