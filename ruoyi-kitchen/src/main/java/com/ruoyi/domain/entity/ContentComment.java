package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 菜谱、动态通用评论实体。 */
@Getter
@Setter
@TableName("ms_comment")
public class ContentComment
{
    @TableId(value = "comment_id", type = IdType.AUTO)
    private Long commentId;
    private String targetType;
    private Long targetId;
    private Long userId;
    private Long parentCommentId;
    private Long replyUserId;
    private String content;
    private Integer likeCount;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
