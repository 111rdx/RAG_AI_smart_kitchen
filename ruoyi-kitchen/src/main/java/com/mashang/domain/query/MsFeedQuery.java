package com.mashang.domain.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsFeedQuery {

    @Schema(description = "用户名")
    private Long authorId;

    @Schema(description = "动态内容")
    private String content;

    @Schema(description = "审核状态")
    private String auditStatus;
}
