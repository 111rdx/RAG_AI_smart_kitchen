package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Mapper 查询使用的内部投影，避免把 JSON 存储字段暴露给接口。 */
@Getter
@Setter
public class RecipeRecord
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
    private String ingredientsJson;
    private String stepsJson;
    private String tagsJson;
    private String tips;
    private String auditStatus;
    private String publishStatus;
    private String rejectReason;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;
    private LocalDateTime publishedTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
