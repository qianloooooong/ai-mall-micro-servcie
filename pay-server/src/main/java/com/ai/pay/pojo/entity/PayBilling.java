package com.ai.pay.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 支付账单表
 * @TableName pay_billing
 */
@TableName(value ="pay_billing")
@Data
public class PayBilling {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 支付订单编号
     */
    private Long payBillingNo;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 支付类型：1-余额支付，2-微信支付，3-支付宝支付
     */
    private Integer paymentType;

    /**
     * 支付金额，单位：分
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
     * 支付状态：0-待提交，1-待支付，2-支付成功，3-支付取消，4-支付超时，5-支付失败
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 支付成功时间
     */
    private LocalDateTime paySuccessTime;

    /**
     * 支付截止时间
     */
    private LocalDateTime payExpireTime;

    /**
     * 支付取消时间
     */
    private LocalDateTime payCancelTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 拓展字段，用于传递不同渠道单独处理的字段
     */
    private String expandJson;
}