package com.ai.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum UserBalanceChangeTypes {
    INIT(1, "初始化余额", "init"),
    RECHARGE(2, "充值", "recharge"),
    PAY(3, "支付", "pay"),
    WITHDRAW(4, "提现", "withdraw"),
    REFUND(5, "退款", "refund"),
    MANUAL(6, "人工调整", "manual");

    private final int code;
    private final String desc;
    private final String type;
}
