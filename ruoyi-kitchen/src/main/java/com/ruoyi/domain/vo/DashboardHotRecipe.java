package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

/** 仪表盘热门菜谱。 */
@Getter
@Setter
public class DashboardHotRecipe
{
    private Long recipeId;
    private String title;
    private Long likeCount;
}
