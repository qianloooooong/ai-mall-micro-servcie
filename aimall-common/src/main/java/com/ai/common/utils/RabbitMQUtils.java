package com.ai.common.utils;

import com.ai.common.exception.RabbitMQException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.DisposableBean;

import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.ai.common.enums.StatusCode.FAILURE;

@Slf4j
@RequiredArgsConstructor
public class RabbitMQUtils implements DisposableBean {

    private final RabbitTemplate rabbitTemplate;

    private static final int MAX_RETRIES = 3;

    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private static final long RETRY_BASE_DELAY_MS = 200L;

    private final ExecutorService retryExecutor = new ThreadPoolExecutor(
            2, 2,
            0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(1024),
            r -> {
                Thread t = new Thread(r, "mq-retry-worker");
                t.setDaemon(false);
                return t;
            },
            new ThreadPoolExecutor.AbortPolicy()
    );

    public void sendMessageWithConfirm(String exchange, String routingKey, Object message) {
        sendMessageWithConfirm(exchange, routingKey, message, MAX_RETRIES);
    }

    public void sendMessageWithConfirm(String exchange, String routingKey, Object message, int maxRetries) {
        maxRetries = maxRetries <= 0 ? MAX_RETRIES : maxRetries;
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        doSendWithRetry(exchange, routingKey, message, maxRetries, 0, result);
        if (!result.join()) {
            throw new RabbitMQException(FAILURE, "消息发送失败，达到最大重试次数，exchange=" + exchange + ", routingKey=" + routingKey + ", msg=" + message);
        }
    }

    private void doSendWithRetry(String exchange, String routingKey, Object message, int maxRetries, int attempt, CompletableFuture<Boolean> result) {
        String msgId = UUID.randomUUID().toString();
        CorrelationData cd = new CorrelationData(msgId);

        AtomicBoolean handled = new AtomicBoolean(false);

        cd.getFuture()
                .orTimeout(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .whenComplete((confirm, ex) -> {
                    if (!handled.compareAndSet(false, true)) {
                        return;
                    }

                    if (ex == null && confirm != null && confirm.isAck()) {
                        if (attempt > 0) {
                            log.info("消息重试发送成功，attempt={}, msgId={}", attempt, msgId);
                        }
                        result.complete(true);
                        return;
                    }

                    String reason = ex != null
                            ? ex.getClass().getSimpleName() + ": " + ex.getMessage() : "NACK, reason=" + (confirm == null ? "unknown" : confirm.getReason());
                    log.warn("消息发送失败，attempt={}/{}, msgId={}, reason={}", attempt, maxRetries, msgId, reason);
                    retryOnFail(exchange, routingKey, message, maxRetries, attempt, result);
                });

        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, message, cd);
        } catch (Exception e) {
            if (handled.compareAndSet(false, true)) {
                log.warn("消息发送同步异常，attempt={}/{}, msgId={}", attempt, maxRetries, msgId, e);
                retryOnFail(exchange, routingKey, message, maxRetries, attempt, result);
            }
        }

    }

    private void retryOnFail(String exchange, String routingKey, Object message, int maxRetries, int attempt, CompletableFuture<Boolean> result) {
        if (attempt >= maxRetries) {
            result.complete(false);
            return;
        }

        long delay = RETRY_BASE_DELAY_MS * (1L << attempt);
        CompletableFuture.runAsync(
                () -> {
                    try {
                        doSendWithRetry(exchange, routingKey, message, maxRetries, attempt + 1, result);
                    } catch (Exception e) {
                        log.error("异步重试任务执行异常，attempt={}", attempt + 1, e);
                    }
                },
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS, retryExecutor)
        );
    }

    @Override
    public void destroy() {
        retryExecutor.shutdown();
        try {
            if (!retryExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                retryExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            retryExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
