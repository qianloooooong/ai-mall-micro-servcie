package com.ai.user.pojo.vo;

import lombok.Data;


@Data
public class UserVO {

    private Long id;

    private Long userNo;

    private String username;

    private String nickname;

    private String avatar;

    private Integer gender;
}