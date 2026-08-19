package com.mashang.domain.entity;

import com.ruoyi.common.annotation.Excel;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Data;

@Data
public class AppUser extends BaseEntity {
    private Long userId;

    private String phonenumber;

    private String password;

    private String nickName;

    private String avatar;

    private String status;
}