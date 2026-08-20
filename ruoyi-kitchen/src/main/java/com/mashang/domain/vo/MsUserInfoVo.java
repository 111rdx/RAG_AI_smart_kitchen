package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsUserInfoVo {

    @Schema(description = "用户Id")
    private Long userId;

    @Schema(description = "电话号码")
    private String phonenumber;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "头像")
    private String avatar;

    @Schema(description = "状态")
    private String status;
}
