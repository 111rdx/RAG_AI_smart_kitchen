package com.mashang.domain.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsFeedbackQuery {

    @Schema(description = "反馈用户")
    private String userName;

    @Schema(description = "反馈内容")
    private String content;
}
