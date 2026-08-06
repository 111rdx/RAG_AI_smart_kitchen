package com.ruoyi.service;

import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.domain.vo.RecipeResponse;
import com.ruoyi.domain.vo.RecipeReviewSummaryResponse;
import java.util.List;

/** 菜谱业务服务接口。 */
public interface IRecipeService
{
    List<RecipeResponse> listPublic(RecipeQuery query);

    RecipeResponse getPublic(Long recipeId);

    List<RecipeResponse> listMine(Long authorId, RecipeQuery query);

    RecipeResponse getMine(Long recipeId, Long authorId);

    Long createDraft(Long authorId, RecipeSaveRequest request);

    void updateDraft(Long recipeId, Long authorId, RecipeSaveRequest request);

    void submit(Long recipeId, Long authorId);

    void deleteMine(Long recipeId, Long authorId);

    List<RecipeResponse> listAdmin(RecipeQuery query);

    RecipeResponse getAdmin(Long recipeId);

    RecipeReviewSummaryResponse getReviewSummary();

    Long createAdmin(Long operatorId, RecipeSaveRequest request);

    void updateAdmin(Long recipeId, RecipeSaveRequest request);

    void changePublishStatus(Long recipeId, String publishStatus);

    void approve(Long recipeId, Long operatorId);

    void reject(Long recipeId, Long operatorId, String reason);

    void deleteAdmin(Long recipeId);
}
