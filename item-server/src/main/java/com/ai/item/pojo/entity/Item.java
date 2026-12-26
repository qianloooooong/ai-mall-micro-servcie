package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品表
 * @TableName item
 */
@TableName(value ="item")
@Data
public class Item {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 商品编号
     */
    private Long itemNo;

    /**
     * 商品名称
     */
    private String name;

    /**
     * 商品描述
     */
    private String description;

    /**
     * 商品图片
     */
    private String image;

    /**
     * 商品类别
     */
    private Long category;

    /**
     * 商品品牌
     */
    private Long brand;

    /**
     * 商品状态：0-下架，1-正常，2-秒杀商品
     */
    private Integer status;

    /**
     * 是否广告：0-否，1-是
     */
    private Integer isAd;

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