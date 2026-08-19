package com.mashang.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsSignCreate {

    @Schema(description = "用户Id")
    private String userId;

    @Schema(description = "菜谱Id")
    private Long recipeId;

    @Schema(description = "打卡备注")
    private String signText;
}
