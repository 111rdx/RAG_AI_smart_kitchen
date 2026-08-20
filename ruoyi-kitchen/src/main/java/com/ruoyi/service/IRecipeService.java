package com.ruoyi.service;

import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.domain.vo.RecipeResponse;
import com.ruoyi.domain.vo.RecipeReviewSummaryResponse;
import com.ruoyi.domain.vo.RecipeShareResponse;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.domain.vo.RecipeSearchPage;

import java.util.List;

/** 菜谱业务服务接口。 */
public interface IRecipeService
{
    List<RecipeResponse> listPublic(Long userId, RecipeQuery query);

    RecipeSearchPage searchPublic(Long userId, RecipeQuery query, int pageNum, int pageSize);

    RecommendationPage<RecipeResponse> listRecommended(Long userId, RecipeQuery query, int pageNum, int pageSize,
            String recommendationRequestId, Integer cursor);

    RecipeResponse getPublic(Long userId, Long recipeId);

    RecipeShareResponse getShareInfo(Long recipeId);

    List<RecipeResponse> listFavorites(Long userId, RecipeQuery query);

    void like(Long recipeId, Long userId);

    void unlike(Long recipeId, Long userId);

    void favorite(Long recipeId, Long userId);

    void unfavorite(Long recipeId, Long userId);

    List<RecipeResponse> listMine(Long authorId, RecipeQuery query);

    RecipeResponse getMine(Long recipeId, Long authorId);

    Long createDraft(Long authorId, RecipeSaveRequest request);

    void updateDraft(Long recipeId, Long authorId, RecipeSaveRequest request);

    void submit(Long recipeId, Long authorId);

    void deleteMine(Long recipeId, Long authorId);

    List<RecipeResponse> listAdmin(RecipeQuery query);

    List<RecipeResponse> listReview(RecipeQuery query);

    RecipeResponse getAdmin(Long recipeId);

    RecipeReviewSummaryResponse getReviewSummary();

    Long createAdmin(Long operatorId, RecipeSaveRequest request);

    void updateAdmin(Long recipeId, RecipeSaveRequest request);

    void changePublishStatus(Long recipeId, String publishStatus);

    void approve(Long recipeId, Long operatorId);

    void reject(Long recipeId, Long operatorId, String reason);

    void deleteAdmin(Long recipeId);
}
