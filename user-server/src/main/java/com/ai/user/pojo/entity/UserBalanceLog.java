package com.ai.user.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户余额日志表
 * @TableName user_balance_log
 */
@TableName(value ="user_balance_log")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserBalanceLog {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 幂等请求ID，全局唯一；业务方生成，重试复用；格式：{业务类型}:{业务单号}:user:{userId}:{动作}，如 recharge:RC202411240001:user:1001:success
     */
    private String requestId;

    /**
     * 业务单号，如充值单号、订单号、提现单号、退款单号、调整单号
     */
    private String bizNo;

    /**
     * 变更类型：1-初始化余额，2-充值，3-支付，4-提现，5-退款，6-人工调整
     */
    private Integer changeType;

    /**
     * 变更金额，单位：分，正负：初始化/充值/退款/人工调增为正，支付/提现为负，人工调整按实际方向
     */
    private Long changeAmount;

    /**
     * 变更前余额，单位分
     */
    private Long beforeBalance;

    /**
     * 变更后余额，单位分
     */
    private Long afterBalance;

    /**
     * 操作员ID
     */
    private Long operatorId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}