package com.ai.common.factory;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
public class CacheThreadFactory implements ThreadFactory {

    private final String serviceName;   // 如 "order-service"，从spring.application.name注入
    private final String poolName;      // 如 "redis-rebuild"
    private final boolean daemon;

    private final AtomicInteger seq = new AtomicInteger(1);

    public CacheThreadFactory(String serviceName, String poolName, boolean daemon) {
        this.serviceName = serviceName;
        this.poolName = poolName;
        this.daemon = daemon;
    }

    @Override
    public Thread newThread(Runnable r) {
        Thread t = new Thread(r,
                "cache-" + serviceName + "-" + poolName + "-" + seq.getAndIncrement());
        // 非守护线程：配合 Spring 容器关闭时显式 shutdown，避免任务被静默丢弃
        t.setDaemon(daemon);
        // 保持默认优先级
        t.setPriority(Thread.NORM_PRIORITY);
        // 兜底异常日志
        t.setUncaughtExceptionHandler((thread, ex) ->
                log.error("缓存重建线程 [{}] 发生异常", thread.getName(), ex));
        return t;
    }
}