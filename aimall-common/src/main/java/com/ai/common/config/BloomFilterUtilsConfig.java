package com.ai.common.config;

import com.ai.common.utils.BloomFilterUtils;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
public class BloomFilterUtilsConfig {

    @Bean
    public BloomFilterUtils bloomFilterUtils(StringRedisTemplate redisTemplate, RedissonClient redissonClient) {
        return new BloomFilterUtils(redisTemplate, redissonClient);
    }

}
