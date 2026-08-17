package com.mashang.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class ReportStatVo {

    @Schema(description = "总举报数量")
    private long reportsNum;

    @Schema(description = "待处理数量")
    private long PendingNum;

    @Schema(description = "已回复数量")
    private long processedNum;
}
