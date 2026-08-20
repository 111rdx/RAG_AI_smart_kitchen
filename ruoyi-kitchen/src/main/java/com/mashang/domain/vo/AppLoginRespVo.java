package com.mashang.domain.vo;

import lombok.Data;

@Data
public class AppLoginRespVo {
    private String token;

    private Long userId;

    private String phone;

    private String nickName;

    private String username;

}
