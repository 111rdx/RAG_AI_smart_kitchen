package com.mashang.domain.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsUserQuery {

    @Schema(description = "用户名")
    private String nickName;

    @Schema(description = "手机号")
    private String phonenumber;
}
