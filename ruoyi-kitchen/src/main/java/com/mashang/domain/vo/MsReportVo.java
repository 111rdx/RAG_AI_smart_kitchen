package com.mashang.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
public class MsReportVo {

    @Schema(description = "举报人")
    private String reporterName;

    @Schema(description = "举报对象")
    private String targetType;

    @Schema(description = "原因类型")
    private String reportReason;

    @Schema(description = "举报原因")
    private String reportContent;

    @Schema(description = "状态")
    private String handleResult;

    @Schema(description = "提交时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;


}
