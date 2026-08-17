package com.mashang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
@Schema(name = "反馈参数")
public class MsFeedback {

    @TableId(type = IdType.AUTO)
    private Long feedbackId;

    private String feedbackNo;

    private Long userId;

    private String userName;

    private String feedbackType;

    private String content;

    private String images;

    private String contact;

    private String status;

    private String replyContent;

    private String replyBy;

    private Date replyTime;

    private String createBy;

    private Date createTime;

    private String updateBy;

    private Date updateTime;

    private String remark;

    private String delFlag;
}
