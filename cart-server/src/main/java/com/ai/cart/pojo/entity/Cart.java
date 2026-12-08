package com.ai.cart.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 购物车表
 * @TableName cart
 */
@TableName(value ="cart")
@Data
public class Cart {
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

    /**
     * 逻辑删除：0-未删除，id-已删除
     */
    @TableLogic(value = "0", delval = "id")
    private Long deleted;

    /**
     * 逻辑删除时间
     */
    private LocalDateTime deleteTime;
}