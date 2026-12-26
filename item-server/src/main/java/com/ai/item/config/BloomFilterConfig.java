package com.ai.item.config;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.ai.common.constants.RedisConstants.BRAND_BLOOM_FILTER;
import static com.ai.common.constants.RedisConstants.TAG_BLOOM_FILTER;

@Configuration
@RequiredArgsConstructor
public class BloomFilterConfig {

    private final RedissonClient redissonClient;

    public static final int CAPACITY = 1000000;
    public static final double FALSE_PROBABILITY = 0.03;

    @Bean
    public RBloomFilter<String> tagBloomFilter() {
        RBloomFilter<String> filter = redissonClient.getBloomFilter(TAG_BLOOM_FILTER);
        if (!filter.isExists()) {
            filter.tryInit(CAPACITY, FALSE_PROBABILITY);
        }
        return filter;
    }

    @Bean
    public RBloomFilter<String> brandBloomFilter() {
        RBloomFilter<String> filter = redissonClient.getBloomFilter(BRAND_BLOOM_FILTER);
        if (!filter.isExists()) {
            filter.tryInit(CAPACITY, FALSE_PROBABILITY);
        }
        return filter;
    }
}