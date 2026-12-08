package com.ai.trade.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 订单状态表
 * @TableName order_status
 */
@TableName(value ="order_status")
@Data
public class OrderStatus {
    /**
     * 订单状态ID
     */
    @TableId
    private Integer id;

    /**
     * 订单状态
     */
    private String status;
}