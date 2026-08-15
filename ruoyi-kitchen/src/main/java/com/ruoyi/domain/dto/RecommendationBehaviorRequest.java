package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 单条推荐行为上报。 */
@Getter
@Setter
public class RecommendationBehaviorRequest
{
    @NotBlank(message = "行为类型不能为空")
    private String behaviorType;

    @NotBlank(message = "目标类型不能为空")
    private String targetType;

    private Long targetId;

    @NotBlank(message = "行为来源不能为空")
    private String source;

    @Size(max = 100, message = "搜索词不能超过100个字符")
    private String keyword;
}
