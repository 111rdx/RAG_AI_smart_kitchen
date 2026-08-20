package com.ruoyi.domain.dto;

import lombok.Getter;
import lombok.Setter;
import jakarta.validation.constraints.Size;

@Getter
@Setter
public class RecipeQuery
{
    @Size(max = 100, message = "搜索词不能超过100个字符")
    private String keyword;
    private Long categoryId;
    private String difficulty;
    private String auditStatus;
    private String publishStatus;
}
