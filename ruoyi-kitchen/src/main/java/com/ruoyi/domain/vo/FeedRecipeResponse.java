package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

/** 动态中展示的关联菜谱摘要。 */
@Getter
@Setter
public class FeedRecipeResponse
{
    private Long recipeId;
    private String title;
    private String coverUrl;
    private String difficulty;
    private Integer cookMinutes;
}
