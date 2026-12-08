package com.ai.trade.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单商品表
 * @TableName order_item
 */
@TableName(value ="order_item")
@Data
public class OrderItem {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 商品ID
     */
    private Long itemId;

    /**
     * 商品SKU ID
     */
    private Long itemSkuId;

    /**
     * 商品名称
     */
    private String itemName;

    /**
     * 商品图片
     */
    private String skuImage;

    /**
     * 商品SKU名称
     */
    private String skuName;

    /**
     * 商品价格，单位：分
     */
    private Long skuPrice;

    /**
     * 商品折扣价格，单位：分
     */
    private Long skuDiscountAmount;

    /**
     * 商品规格
     */
    private String skuSpecification;

    /**
     * 规格份数
     */
    private int skuQuantity;

    /**
     * 商品数量，限制小于等于999
     */
    private int number;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}