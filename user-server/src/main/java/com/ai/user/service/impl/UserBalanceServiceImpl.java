package com.ai.user.service.impl;

import com.ai.common.enums.UserBalanceChangeTypes;
import com.ai.user.mapper.UserBalanceMapper;
import com.ai.user.pojo.entity.UserBalance;
import com.ai.user.pojo.entity.UserBalanceLog;
import com.ai.user.service.UserBalanceLogService;
import com.ai.user.service.UserBalanceService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static com.ai.common.constants.RequestIdConstants.USER_BALANCE_INIT;

@Service
@RequiredArgsConstructor
public class UserBalanceServiceImpl extends ServiceImpl<UserBalanceMapper, UserBalance>
    implements UserBalanceService {

    private static final long INIT_BALANCE = 0L;
    private static final long INIT_VERSION = 0L;

    private final UserBalanceLogService userBalanceLogService;

    private final UserBalanceMapper userBalanceMapper;

    @Override
    @Transactional
    public void init(Long userId) {
        LocalDateTime now = LocalDateTime.now();

        UserBalance userBalance = UserBalance.builder()
                .userId(userId)
                .balance(INIT_BALANCE)
                .version(INIT_VERSION)
                .createTime(now)
                .updateTime(now)
                .build();
        save(userBalance);

        UserBalanceLog userBalanceLog = UserBalanceLog.builder()
                .userId(userId)
                .requestId(USER_BALANCE_INIT + userId)
                .changeType(UserBalanceChangeTypes.INIT.getCode())
                .changeAmount(INIT_BALANCE)
                .beforeBalance(INIT_BALANCE)
                .afterBalance(INIT_BALANCE)
                .createTime(now)
                .build();
        try {
            userBalanceLogService.save(userBalanceLog);
        } catch (DuplicateKeyException ignored) {}
    }
}




