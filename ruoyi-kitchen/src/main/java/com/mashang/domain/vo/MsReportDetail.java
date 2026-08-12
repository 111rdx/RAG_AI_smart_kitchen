package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;

public class MsReportDetail {

    @Schema(description = "举报人")
    private String reporterName;

    @Schema(description = "举报对象")
    private String targetType;

    @Schema(description = "举报类型")
    private String reportReason;

    @Schema(description = "举报原因")
    private String reportContent;

    @Schema(description = "状态")
    private String handleResult;

    @Schema(description = "被举报内容Id")
    private Long targetId;
}
