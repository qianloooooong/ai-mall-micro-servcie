package com.ai.common.config;

import com.ai.common.utils.CacheUtils;
import com.ai.common.utils.RedisIdWorker;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CacheConfig {

    @Bean
    @ConditionalOnClass(StringRedisTemplate.class)
    public RedisIdWorker redisIdWorker(StringRedisTemplate template) {
        return new RedisIdWorker(template);
    }

    @Bean
    @ConditionalOnClass({StringRedisTemplate.class, RedissonClient.class})
    public CacheUtils cacheUtils(StringRedisTemplate template, RedissonClient redissonClient,
                                 @Value("${spring.application.name:ai-mall}") String applicationName
    ) {
        return new CacheUtils(template, redissonClient, applicationName);
    }
}
