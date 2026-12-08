package com.ai.user.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UserAddressDTO {
    private Long id;

    private String provinceCode;

    private String cityCode;

    private String countyCode;

    private String name;

    private String address;

    private String phone;
}