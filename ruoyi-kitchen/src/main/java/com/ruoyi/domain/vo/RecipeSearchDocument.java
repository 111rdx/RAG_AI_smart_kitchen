package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class RecipeSearchDocument
{
    private Long recipeId;
    private Long authorId;
    private String authorName;
    private Long categoryId;
    private String categoryName;
    private String title;
    private String summary;
    private List<String> ingredientNames;
    private List<String> tags;
    private String difficulty;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;
    private Long publishedTime;
}
