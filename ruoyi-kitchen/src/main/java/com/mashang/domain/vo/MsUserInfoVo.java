package com.mashang.domain.vo;

import lombok.Data;

@Data
public class MsUserInfoVo {

    private Long userId;

    private String phone;

    private String nickName;

    private String avatar;

    private String status;
}
