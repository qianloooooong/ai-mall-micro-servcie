package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 商品状态表
 * @TableName item_status
 */
@TableName(value ="item_status")
@Data
public class ItemStatus {
    /**
     * 主键ID
     */
    @TableId
    private Integer id;

    /**
     * 商品状态
     */
    private String status;
}