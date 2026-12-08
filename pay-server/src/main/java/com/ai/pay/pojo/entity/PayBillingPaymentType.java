package com.ai.pay.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 支付类型表
 * @TableName pay_billing_payment_type
 */
@TableName(value ="pay_billing_payment_type")
@Data
public class PayBillingPaymentType {
    /**
     * 支付类型ID
     */
    @TableId
    private Integer id;

    /**
     * 支付类型
     */
    private String paymentType;
}