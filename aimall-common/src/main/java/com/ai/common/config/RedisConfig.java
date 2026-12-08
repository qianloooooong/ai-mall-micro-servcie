package com.ai.common.config;

import com.ai.common.utils.RedisIdWorker;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class RedisConfig {

    @Bean
    @ConditionalOnClass(StringRedisTemplate.class)
    public RedisIdWorker redisIdWorker(StringRedisTemplate template) {
        return new RedisIdWorker(template);
    }
}
