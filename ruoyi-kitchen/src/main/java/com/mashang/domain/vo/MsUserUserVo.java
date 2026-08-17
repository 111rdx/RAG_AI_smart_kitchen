package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsUserUserVo {
    @Schema(description = "作品数")
    private Long workCount;

    @Schema(description = "粉丝数")
    private Long fansCount;

    @Schema(description = "获赞数")
    private Long likeCount;

    @Schema(description = "关注数")
    private Long collectCount;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "头像")
    private String region;

    @Schema(description = "签名")
    private String signature;
}
