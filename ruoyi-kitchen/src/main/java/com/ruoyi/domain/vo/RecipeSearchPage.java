package com.ruoyi.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class RecipeSearchPage
{
    private List<RecipeResponse> rows;
    private long total;
    private boolean degraded;
}
