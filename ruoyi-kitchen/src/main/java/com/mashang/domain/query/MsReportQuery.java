package com.mashang.domain.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class MsReportQuery {

    @Schema(description = "举报对象")
    private String targetType;

    @Schema(description = "状态")
    private String status;
}
