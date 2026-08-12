package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class FeedbackStatVo {
    @Schema(description = "总反馈数量")
    private long feedbacksNum;

    @Schema(description = "待处理数量")
    private long PendingNum;

    @Schema(description = "已回复数量")
    private long repliesNum;
}
