package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/** 社区举报响应。 */
@Getter
@Setter
public class ContentReportResponse
{
    private Long reportId;
    private Long reporterId;
    private String reporterName;
    private String targetType;
    private Long targetId;
    private String reason;
    private String description;
    private String status;
    private String handleAction;
    private String handleRemark;
    private Long handleBy;
    private String handlerName;
    private LocalDateTime handleTime;
    private LocalDateTime createTime;
}
