package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * SKU库存变更类型表
 * @TableName item_sku_stock_change_type
 */
@TableName(value ="item_sku_stock_change_type")
@Data
public class ItemSkuStockChangeType {
    /**
     * 主键ID
     */
    @TableId
    private Integer id;

    /**
     * 变更类型
     */
    private String changeType;

    /**
     * 变更类型编码
     */
    private String operationCode;
}