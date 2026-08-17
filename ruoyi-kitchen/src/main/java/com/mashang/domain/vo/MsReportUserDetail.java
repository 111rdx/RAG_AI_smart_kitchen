package com.mashang.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
public class MsReportUserDetail {

    @Schema(description = "举报对象Id")
    private Long targetId;

    @Schema(description = "举报类型")
    private String reportReason;

    @Schema(description = "举报描述")
    private String reportContent;

    @Schema(description = "举报时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;

    @Schema(description = "处罚措施")
    private String handleResult;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "处理结果")
    private String handleRemark;

    @Schema(description = "处理时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date handleTime;
}
