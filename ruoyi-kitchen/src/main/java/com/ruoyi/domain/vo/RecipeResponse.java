package com.ruoyi.domain.vo;

import com.ruoyi.domain.dto.RecipeIngredientRequest;
import com.ruoyi.domain.dto.RecipeStepRequest;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
public class RecipeResponse
{
    private Long recipeId;
    private Long authorId;
    private String authorName;
    private String authorAvatar;
    private Long categoryId;
    private String categoryName;
    private String title;
    private String coverUrl;
    private String summary;
    private String difficulty;
    private Integer cookMinutes;
    private Integer servings;
    private List<RecipeIngredientRequest> ingredients;
    private List<RecipeStepRequest> steps;
    private List<String> tags;
    private String tips;
    private String auditStatus;
    private String publishStatus;
    private String rejectReason;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Boolean liked;
    private Boolean favorited;
    private Integer viewCount;
    private LocalDateTime publishedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
