package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 社区动态实体。 */
@Getter
@Setter
@TableName("ms_feed")
public class Feed
{
    @TableId(value = "feed_id", type = IdType.AUTO)
    private Long feedId;
    private Long authorId;
    private Long recipeId;
    private String content;
    private String mediaJson;
    private String topicsJson;
    private String location;
    private String visibility;
    private String auditStatus;
    private Long auditBy;
    private LocalDateTime auditTime;
    private String rejectReason;
    private Integer likeCount;
    private Integer commentCount;
    private LocalDateTime publishedTime;
    private String delFlag;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
