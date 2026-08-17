package com.mashang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.util.Date;

@Data
public class MsReport {

    @TableId(type = IdType.AUTO)
    private Long reportId;

    private String reportNo;

    private Long reporterId;

    private String reporterName;

    private String reporterPhone;

    private String targetType;

    private Long targetId;

    private String targetTitle;

    private Long targetUserId;

    private String targetUserName;

    private String reportReason;

    private String reportContent;

    private String reportImages;

    private String status;

    private String handleResult;

    private String handleRemark;

    private String handleLimit;

    private String handleBy;

    private Date handleTime;

    private String createBy;

    private Date createTime;

    private String updateBy;

    private Date updateTime;

    private String remark;

    private String delFlag;
}
