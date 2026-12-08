package com.ai.user.pojo.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 区域代码表
 * @TableName region_code
 */
@TableName(value ="region_code")
@Data
public class RegionCode {
    /**
     * 区域代码
     */
    @TableId
    private String id;

    /**
     * 父区域代码
     */
    private String pid;

    /**
     * 区域名称
     */
    private String name;
}