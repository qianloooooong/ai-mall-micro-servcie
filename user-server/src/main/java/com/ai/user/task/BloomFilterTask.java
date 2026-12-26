package com.ai.user.task;

import com.ai.common.utils.BloomFilterUtils;
import com.ai.user.init.BloomFilterWarmUpRunner;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import static com.ai.common.constants.RedisConstants.*;
import static com.ai.user.config.BloomFilterConfig.CAPACITY;
import static com.ai.user.config.BloomFilterConfig.FALSE_PROBABILITY;

@Slf4j
@Component
@RequiredArgsConstructor
public class BloomFilterTask {

    private final BloomFilterWarmUpRunner bloomFilterWarmUpRunner;
    
    private final BloomFilterUtils bloomFilterUtils;
    
    @Scheduled(cron = "0 0 3 * * ?")
    public void rebuildUsernameBloomFilter() {
        bloomFilterUtils.rebuild(
                USERNAME_BLOOM_FILTER, bloomFilterWarmUpRunner::warmUpUsers,
                "userBloomFilter", CAPACITY, FALSE_PROBABILITY
        );
    }

    @Scheduled(cron = "0 5 3 * * ?")
    public void rebuildUserAuthMobileBloomFilter() {
        bloomFilterUtils.rebuild(
                MOBILE_BLOOM_FILTER, bloomFilterWarmUpRunner::warmUpUserAuthMobile,
                "userAuthMobileBloomFilter", CAPACITY, FALSE_PROBABILITY
        );
    }

    @Scheduled(cron = "0 10 3 * * ?")
    public void rebuildUserAuthEmailBloomFilter() {
        bloomFilterUtils.rebuild(
                EMAIL_BLOOM_FILTER, bloomFilterWarmUpRunner::warmUpUserAuthEmail,
                "userAuthEmailBloomFilter", CAPACITY, FALSE_PROBABILITY
        );
    }
}
