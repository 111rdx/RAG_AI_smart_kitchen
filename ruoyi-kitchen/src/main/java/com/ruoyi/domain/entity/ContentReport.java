package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

/** 社区内容举报实体。 */
@Getter
@Setter
@TableName("ms_content_report")
public class ContentReport
{
    @TableId(value = "report_id", type = IdType.AUTO)
    private Long reportId;
    private Long reporterId;
    private String targetType;
    private Long targetId;
    private String reason;
    private String description;
    private String status;
    private String handleAction;
    private String handleRemark;
    private Long handleBy;
    private LocalDateTime handleTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
