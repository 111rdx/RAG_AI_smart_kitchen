package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeCategoryResponse
{
    private Long categoryId;
    private String categoryCode;
    private String categoryName;
    private String icon;
    private String themeColor;
    private String description;
    private Integer sortNo;
    private String status;
    private Long recipeCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
