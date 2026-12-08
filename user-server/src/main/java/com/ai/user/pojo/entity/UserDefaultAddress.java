package com.ai.user.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户默认地址表
 * @TableName user_default_address
 */
@TableName(value ="user_default_address")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDefaultAddress {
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
     * 地址ID
     */
    private Long addressId;
}