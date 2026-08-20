package com.ruoyi.service;

import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.vo.RecipeSearchIdPage;
import com.ruoyi.domain.vo.SearchIndexStatusResponse;
import com.ruoyi.enums.search.SearchAggregateType;

import java.util.Collection;

public interface IRecipeSearchEngine
{
    RecipeSearchIdPage search(Long userId, RecipeQuery query, int pageNum, int pageSize);

    void synchronize(SearchAggregateType aggregateType, Long aggregateId);

    long rebuild();

    SearchIndexStatusResponse status();

    boolean isAvailable();

    void deleteRecipes(Collection<Long> recipeIds);
}
