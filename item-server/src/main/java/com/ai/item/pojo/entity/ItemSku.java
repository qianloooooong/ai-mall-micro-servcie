package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品SKU表；specification与quantity共同描述SKU售卖规格和份数，如规格500g/袋、份数2，即售卖500g/袋×2，价格100元即该组合总价
 * @TableName item_sku
 */
@TableName(value ="item_sku")
@Data
public class ItemSku {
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
     * 商品SKU编号
     */
    private Long itemSkuNo;

    /**
     * 商品SKU名称
     */
    private String name;

    /**
     * 商品SKU图片
     */
    private String image;

    /**
     * 商品规格，如：500g/袋、30cm×20cm；与quantity共同描述SKU售卖规格和份数
     */
    private String specification;

    /**
     * 规格份数，与specification共同描述SKU售卖规格和份数
     */
    private Integer quantity;

    /**
     * 规格结算总价，单位：分
     */
    private Long price;

    /**
     * 商品SKU库存，按规格份数扣减：购买1份该SKU扣1，与quantity无关
     */
    private Integer stock;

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