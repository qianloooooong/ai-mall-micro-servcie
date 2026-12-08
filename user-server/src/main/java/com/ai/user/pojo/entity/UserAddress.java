package com.ai.user.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 用户地址表
 * @TableName user_address
 */
@TableName(value ="user_address")
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserAddress {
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
     * 收货人姓名
     */
    private String name;

    /**
     * 省份代码
     */
    private String provinceCode;

    /**
     * 城市代码
     */
    private String cityCode;

    /**
     * 区县代码
     */
    private String countyCode;

    /**
     * 省市区全称快照，如“北京市市辖区东城区”，与element-china-area-data v6.1一致
     */
    private String regionName;

    /**
     * 地址加密密钥版本
     */
    private String addressKeyVersion;

    /**
     * 联系方式加密密钥版本
     */
    private String phoneKeyVersion;

    /**
     * 脱敏展示，如138****8000
     */
    private String phoneMasked;

    /**
     * 是否默认地址：0-否，1-是
     */
    private Integer isDefault;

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

    /**
     * 地址aes-256-gcm密文
     */
    private byte[] addressCipher;

    /**
     * 联系方式aes-256-gcm密文
     */
    private byte[] phoneCipher;
}