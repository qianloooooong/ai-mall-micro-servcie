package com.ai.pay.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 退款账单表
 * @TableName refund_billing
 */
@TableName(value ="refund_billing")
@Data
public class RefundBilling {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 退款订单编号
     */
    private Long refundBillingNo;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 支付订单ID
     */
    private Long payBillingId;

    /**
     * 退款类型：1-余额退款，2-微信退款，3-支付宝退款
     */
    private Integer refundType;

    /**
     * 退款金额，单位：分
     */
    private Long amount;

    /**
     * 第三方返回业务码
     */
    private String resultCode;

    /**
     * 第三方返回提示信息
     */
    private String resultMsg;

    /**
     * 退款状态：0-待提交，1-待退款，2-退款成功，3-退款失败
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 退款成功时间
     */
    private LocalDateTime refundSuccessTime;

    /**
     * 退款失败时间
     */
    private LocalDateTime refundFailTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 拓展字段，用于传递不同渠道单独处理的字段
     */
    private String expandJson;
}