package com.ai.pay.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 支付状态表
 * @TableName pay_billing_status
 */
@TableName(value ="pay_billing_status")
@Data
public class PayBillingStatus {
    /**
     * 支付状态ID
     */
    @TableId
    private Integer id;

    /**
     * 支付状态
     */
    private String status;
}