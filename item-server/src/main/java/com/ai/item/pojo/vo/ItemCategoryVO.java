package com.ai.item.pojo.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ItemCategoryVO {

    private Long id;

    private String name;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}