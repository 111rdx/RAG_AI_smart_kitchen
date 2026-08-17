package com.mashang.domain.create;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsReportCreate {

    @Schema(description = "举报对象Id")
    private Long targetId;

    @Schema(description = "举报原因")
    private String reportReason;

    @Schema(description = "补充描述")
    private String reportContent;
}
