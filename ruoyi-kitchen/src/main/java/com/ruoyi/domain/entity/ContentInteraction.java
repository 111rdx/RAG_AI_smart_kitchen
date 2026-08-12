package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 内容点赞、收藏记录。 */
@Getter
@Setter
@TableName("ms_content_interaction")
public class ContentInteraction
{
    @TableId(value = "interaction_id", type = IdType.AUTO)
    private Long interactionId;
    private Long userId;
    private String targetType;
    private Long targetId;
    private String actionType;
    private LocalDateTime createTime;
}
