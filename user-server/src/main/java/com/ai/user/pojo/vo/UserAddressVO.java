package com.ai.user.pojo.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserAddressVO {

    private Long id;

    private String name;

    private String regionName;

    private Integer isDefault;

    private String address;

    private String phone;
}