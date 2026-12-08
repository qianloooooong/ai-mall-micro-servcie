package com.ai.trade.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单表
 * @TableName order
 */
@TableName(value ="order")
@Data
public class Order {
    /**
     * 主键ID
     */
    @TableId
    private Long id;

    /**
     * 订单编号
     */
    private Long orderNo;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 订单实际支付金额，单位：分，包含运费
     */
    private Long totalPrice;

    /**
     * 运费金额，单位：分
     */
    private Long freightAmount;

    /**
     * 订单状态：1-未付款，2-已付款，3-已发货，4-确认收货，5-已评价，6-交易取消，7-已退款
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 支付时间
     */
    private LocalDateTime payTime;

    /**
     * 发货时间
     */
    private LocalDateTime consignTime;

    /**
     * 确认收货时间
     */
    private LocalDateTime confirmTime;

    /**
     * 评价时间
     */
    private LocalDateTime commentTime;

    /**
     * 取消时间
     */
    private LocalDateTime cancelTime;

    /**
     * 退款时间
     */
    private LocalDateTime refundTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 收货人姓名
     */
    private String name;

    /**
     * 省市区全称快照，如“北京市市辖区东城区”，与element-china-area-data v6.1一致
     */
    private String regionName;

    /**
     * 加密密钥版本
     */
    private String keyVersion;

    /**
     * 脱敏展示，如138****8000
     */
    private String phoneMasked;

    /**
     * 逻辑删除：0-未删除，id-已删除
     */
    @TableLogic(value = "0", delval = "id")
    private Long deleted;

    /**
     * 删除时间
     */
    private LocalDateTime deleteTime;

    /**
     * 地址aes-256-gcm密文
     */
    private byte[] addressCipher;

    /**
     * 联系方式aes-256-gcm密文
     */
    private byte[] phoneCipher;
}