package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class RecipeSearchIndexRecord
{
    private Long recipeId;
    private Long authorId;
    private String authorName;
    private String authorAvatar;
    private String authorStatus;
    private String authorDeleteFlag;
    private Long categoryId;
    private String categoryName;
    private String categoryStatus;
    private String title;
    private String summary;
    private String ingredientsJson;
    private String tagsJson;
    private String difficulty;
    private String auditStatus;
    private String publishStatus;
    private String deleteFlag;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;
    private LocalDateTime publishedTime;
}
