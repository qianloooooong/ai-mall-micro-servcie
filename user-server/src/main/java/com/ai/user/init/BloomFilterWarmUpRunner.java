package com.ai.user.init;

import com.ai.common.utils.BloomFilterUtils;
import com.ai.user.pojo.entity.User;
import com.ai.user.pojo.entity.UserAuthEmail;
import com.ai.user.pojo.entity.UserAuthMobile;
import com.ai.user.service.UserAuthEmailService;
import com.ai.user.service.UserAuthMobileService;
import com.ai.user.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import static com.ai.common.utils.BloomFilterUtils.BATCH_SIZE;

@Slf4j
@Component
@RequiredArgsConstructor
public class BloomFilterWarmUpRunner implements ApplicationRunner {

    private final UserService userService;

    private final UserAuthMobileService userAuthMobileService;

    private final UserAuthEmailService userAuthEmailService;

    private final RBloomFilter<String> usernameBloomFilter;

    private final RBloomFilter<byte[]> mobileBloomFilter;

    private final RBloomFilter<byte[]> emailBloomFilter;

    private final BloomFilterUtils bloomFilterUtils;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        bloomFilterUtils.warmUp(
                usernameBloomFilter,
                "usernameBloomFilter",
                lastId -> userService.lambdaQuery()
                        .gt(User::getId, lastId)
                        .orderByAsc(User::getId)
                        .last("limit " + BATCH_SIZE)
                        .list(),
                User::getId,
                User::getUsername
        );
        bloomFilterUtils.warmUp(
                mobileBloomFilter,
                "mobileBloomFilter",
                lastId -> userAuthMobileService.lambdaQuery()
                    .gt(UserAuthMobile::getId, lastId)
                    .orderByAsc(UserAuthMobile::getId)
                    .last("limit " + BATCH_SIZE)
                    .list(),
                UserAuthMobile::getId,
                UserAuthMobile::getMobileHash
        );
        bloomFilterUtils.warmUp(
                emailBloomFilter,
                "emailBloomFilter",
                lastId -> userAuthEmailService.lambdaQuery()
                    .gt(UserAuthEmail::getId, lastId)
                    .orderByAsc(UserAuthEmail::getId)
                    .last("limit " + BATCH_SIZE)
                    .list(),
                UserAuthEmail::getId,
                UserAuthEmail::getEmailHash
        );
    }
}
