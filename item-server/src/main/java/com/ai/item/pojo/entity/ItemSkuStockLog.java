package com.ai.item.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.util.Date;
import lombok.Data;

/**
 * SKU库存流水表
 * @TableName item_sku_stock_log
 */
@TableName(value ="item_sku_stock_log")
@Data
public class ItemSkuStockLog {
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
     * 商品SKU ID
     */
    private Long itemSkuId;

    /**
     * 业务单号
     */
    private String bizNo;

    /**
     * 幂等请求ID，全局唯一，一次库存变更一个；由业务方生成并透传，重试必须复用同一ID；格式：{业务类型}:{业务单号}:sku:{itemSkuId}:{动作}，如order:202411230001:sku:1001:deduct
     */
    private String requestId;

    /**
     * 变更类型：1-初始化库存，2-入库，3-下单扣减，4-取消回滚，5-人工调整
     */
    private Integer changeType;

    /**
     * 变更数量，正负：初始化/入库为正，下单扣减为负，取消回滚为正，人工调整按实际方向
     */
    private int changeNum;

    /**
     * 变更前库存
     */
    private int beforeStock;

    /**
     * 变更后库存
     */
    private int afterStock;

    /**
     * 操作员ID
     */
    private Long operatorId;

    /**
     * 创建时间
     */
    private Date createTime;
}