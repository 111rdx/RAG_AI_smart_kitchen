package com.ruoyi.domain.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeQuery
{
    private String keyword;
    private Long categoryId;
    private String difficulty;
    private String auditStatus;
    private String publishStatus;
}
