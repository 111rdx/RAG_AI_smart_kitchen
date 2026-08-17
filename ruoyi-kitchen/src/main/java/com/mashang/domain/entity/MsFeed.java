package com.mashang.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.util.Date;

@Data
public class MsFeed {

    @TableId(type = IdType.AUTO)
    private Long feedId;

    private Long authorId;

    private Long recipeId;

    private Long remindId;

    private String content;

    private String mediaJson;

    private String topicsJson;

    private String location;

    private String visibility;

    private String auditStatus;

    private Long auditBy;

    private Date auditTime;

    private String rejectReason;

    private Long likeCount;

    private Long commentCount;

    private Date publishedTime;

    private String delFlag;

    private Date createTime;

    private Date updateTime;
}
