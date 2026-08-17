package com.mashang.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsFeedbackCreate {

    @Schema(description = "反馈类型")
    private String feedbackType;

    @Schema(description = "问题描述")
    private String content;

    @Schema(description = "截图上传")
    private String images;

    @Schema(description = "联系方式（选填）")
    private String contact;
}
