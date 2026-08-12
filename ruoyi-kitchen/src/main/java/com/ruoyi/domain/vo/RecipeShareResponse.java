package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeShareResponse
{
    private Long recipeId;
    private String title;
    private String summary;
    private String coverUrl;
    private String sharePath;
}
