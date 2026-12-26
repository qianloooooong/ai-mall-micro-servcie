package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Date;

/**
 * 商品秒杀表
 * @TableName item_seckill
 */
@TableName(value ="item_seckill")
@Data
public class ItemSeckill {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 商品ID
     */
    private Long itemId;

    /**
     * 秒杀时间
     */
    private Date seckillTime;

    /**
     * 折扣价格，单位：分
     */
    private Long discountPrice;

    /**
     * 折扣率，如：8折为80
     */
    private Integer discountRate;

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