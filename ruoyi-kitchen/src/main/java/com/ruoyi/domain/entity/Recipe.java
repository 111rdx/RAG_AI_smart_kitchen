package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_recipe")
public class Recipe
{
    @TableId(value = "recipe_id", type = IdType.AUTO)
    private Long recipeId;
    private Long authorId;
    private Long categoryId;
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
    private Long auditBy;
    private LocalDateTime auditTime;
    private String rejectReason;
    private Integer likeCount;
    private Integer favoriteCount;
    private Integer commentCount;
    private Integer viewCount;
    private LocalDateTime publishedTime;
    private String delFlag;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
