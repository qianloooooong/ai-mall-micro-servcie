package com.ai.user.service;

import com.ai.user.pojo.entity.UserBalance;
import com.baomidou.mybatisplus.extension.service.IService;

public interface UserBalanceService extends IService<UserBalance> {

    void init(Long id);
}
