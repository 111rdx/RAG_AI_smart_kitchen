package com.ruoyi.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class RecipeSearchIdPage
{
    private List<Long> recipeIds;
    private long total;
}
