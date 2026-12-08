package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 商品品牌表
 * @TableName item_brand
 */
@TableName(value ="item_brand")
@Data
public class ItemBrand {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 商品品牌名称
     */
    private String name;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 逻辑删除：0-未删除，id-已删除
     */
    @TableLogic(value = "0", delval = "id")
    private Long deleted;

    /**
     * 逻辑删除时间
     */
    private Date deleteTime;
}