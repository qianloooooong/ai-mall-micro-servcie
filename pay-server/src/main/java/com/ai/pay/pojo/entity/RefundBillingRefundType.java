package com.ai.pay.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 退款类型表
 * @TableName refund_billing_refund_type
 */
@TableName(value ="refund_billing_refund_type")
@Data
public class RefundBillingRefundType {
    /**
     * 退款类型ID
     */
    @TableId
    private Integer id;

    /**
     * 退款类型
     */
    private String refundType;
}