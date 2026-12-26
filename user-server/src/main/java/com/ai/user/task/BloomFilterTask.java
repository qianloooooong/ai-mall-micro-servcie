package com.ai.user.task;

import com.ai.common.utils.BloomFilterUtils;
import com.ai.user.pojo.entity.User;
import com.ai.user.pojo.entity.UserAuthEmail;
import com.ai.user.pojo.entity.UserAuthMobile;
import com.ai.user.service.UserAuthEmailService;
import com.ai.user.service.UserAuthMobileService;
import com.ai.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import static com.ai.common.constants.RedisConstants.*;
import static com.ai.common.utils.BloomFilterUtils.BATCH_SIZE;
import static com.ai.user.config.BloomFilterConfig.CAPACITY;
import static com.ai.user.config.BloomFilterConfig.FALSE_PROBABILITY;


@Slf4j
@Component
@RequiredArgsConstructor
public class BloomFilterTask {

    private final UserService userService;

    private final UserAuthMobileService userAuthMobileService;

    private final UserAuthEmailService userAuthEmailService;
    
    private final BloomFilterUtils bloomFilterUtils;
    
    @Scheduled(cron = "0 0 3 * * ?")
    public void rebuildUsernameBloomFilter() {
        String usernameBloomFilterName = "usernameBloomFilter";
        bloomFilterUtils.rebuild(
                USERNAME_BLOOM_FILTER,
                rebuildFilter -> bloomFilterUtils.warmUp(
                        rebuildFilter,
                        usernameBloomFilterName,
                        lastId -> userService.lambdaQuery()
                                .gt(User::getId, lastId)
                                .orderByAsc(User::getId)
                                .last("limit " + BATCH_SIZE)
                                .list(),
                        User::getId,
                        User::getUsername
                ),
                usernameBloomFilterName,
                CAPACITY,
                FALSE_PROBABILITY
        );
    }

    @Scheduled(cron = "0 5 3 * * ?")
    public void rebuildUserAuthMobileBloomFilter() {
        String mobileBloomFilterName = "mobileBloomFilter";
        bloomFilterUtils.rebuild(
                MOBILE_BLOOM_FILTER,
                rebuildFilter -> bloomFilterUtils.warmUp(
                        rebuildFilter,
                        mobileBloomFilterName,
                        lastId -> userAuthMobileService.lambdaQuery()
                                .gt(UserAuthMobile::getId, lastId)
                                .orderByAsc(UserAuthMobile::getId)
                                .last("limit " + BATCH_SIZE)
                                .list(),
                        UserAuthMobile::getId,
                        UserAuthMobile::getMobileHash
                ),
                mobileBloomFilterName,
                CAPACITY,
                FALSE_PROBABILITY
        );
    }

    @Scheduled(cron = "0 10 3 * * ?")
    public void rebuildUserAuthEmailBloomFilter() {
        String emailBloomFilterName = "emailBloomFilter";
        bloomFilterUtils.rebuild(
                EMAIL_BLOOM_FILTER,
                rebuildFilter -> bloomFilterUtils.warmUp(
                        rebuildFilter,
                        emailBloomFilterName,
                        lastId -> userAuthEmailService.lambdaQuery()
                                .gt(UserAuthEmail::getId, lastId)
                                .orderByAsc(UserAuthEmail::getId)
                                .last("limit " + BATCH_SIZE)
                                .list(),
                        UserAuthEmail::getId,
                        UserAuthEmail::getEmailHash
                ),
                emailBloomFilterName,
                CAPACITY,
                FALSE_PROBABILITY
        );
    }
}
