package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeCategoryRequest
{
    @NotBlank(message = "分类编码不能为空")
    @Pattern(regexp = "[a-z][a-z0-9_]{1,31}", message = "分类编码须为小写字母开头的字母、数字或下划线")
    private String categoryCode;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 50, message = "分类名称不能超过50个字符")
    private String categoryName;

    @Size(max = 100, message = "图标不能超过100个字符")
    private String icon;

    @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "主题色须为#RRGGBB格式")
    private String themeColor;

    @Size(max = 255, message = "分类描述不能超过255个字符")
    private String description;

    @NotNull(message = "排序值不能为空")
    private Integer sortNo;

    @NotBlank(message = "分类状态不能为空")
    @Pattern(regexp = "[01]", message = "分类状态只能为0或1")
    private String status;
}
