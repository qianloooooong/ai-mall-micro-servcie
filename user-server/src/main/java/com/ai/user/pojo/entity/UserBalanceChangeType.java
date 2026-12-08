package com.ai.user.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 用户余额变更类型表
 * @TableName user_balance_change_type
 */
@TableName(value ="user_balance_change_type")
@Data
public class UserBalanceChangeType {
    /**
     * 变更类型ID
     */
    @TableId
    private Integer id;

    /**
     * 变更类型
     */
    private String changeType;

    /**
     * 变更类型编码
     */
    private String operationCode;
}