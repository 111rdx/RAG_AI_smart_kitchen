package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 用户推荐行为日志。 */
@Getter
@Setter
@TableName("ms_recommendation_behavior")
public class RecommendationBehavior
{
    @TableId(value = "behavior_id", type = IdType.AUTO)
    private Long behaviorId;
    private Long userId;
    private String behaviorType;
    private String targetType;
    private Long targetId;
    private String source;
    private String keyword;
    private LocalDateTime createTime;
}
