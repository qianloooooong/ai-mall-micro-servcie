package com.ai.pay.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 退款状态表
 * @TableName refund_billing_status
 */
@TableName(value ="refund_billing_status")
@Data
public class RefundBillingStatus {
    /**
     * 退款状态ID
     */
    @TableId
    private Integer id;

    /**
     * 退款状态
     */
    private String status;
}