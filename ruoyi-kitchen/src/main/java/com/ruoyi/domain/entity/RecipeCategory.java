package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_recipe_category")
public class RecipeCategory
{
    @TableId(value = "category_id", type = IdType.AUTO)
    private Long categoryId;
    private Long parentId;
    private String categoryCode;
    private String categoryName;
    private String icon;
    private String themeColor;
    private String description;
    private Integer sortNo;
    private String status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
