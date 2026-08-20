package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.entity.Recipe;
import com.ruoyi.domain.vo.RecommendationCandidateRecord;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.domain.vo.RecipeReviewSummaryResponse;
import com.ruoyi.domain.vo.RecipeSearchIndexRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Collection;

@Mapper
public interface RecipeMapper extends BaseMapper<Recipe>
{
    List<RecipeRecord> selectPublicList(@Param("userId") Long userId, @Param("query") RecipeQuery query);

    RecipeRecord selectPublicById(Long recipeId);

    List<RecipeRecord> selectPublicByIds(@Param("userId") Long userId,
            @Param("recipeIds") Collection<Long> recipeIds);

    List<RecommendationCandidateRecord> selectRecommendationCandidates(@Param("userId") Long userId,
            @Param("query") RecipeQuery query, @Param("categoryIds") Collection<Long> categoryIds,
            @Param("topics") Collection<String> topics, @Param("channel") String channel,
            @Param("limit") int limit, @Param("seed") long seed);

    List<RecipeRecord> selectFavoritePublicList(@Param("userId") Long userId, @Param("query") RecipeQuery query);

    List<RecipeRecord> selectOwnerList(@Param("authorId") Long authorId, @Param("query") RecipeQuery query);

    RecipeRecord selectOwnerById(@Param("recipeId") Long recipeId, @Param("authorId") Long authorId);

    List<RecipeRecord> selectAdminList(@Param("query") RecipeQuery query);

    List<RecipeRecord> selectReviewList(@Param("query") RecipeQuery query);

    RecipeRecord selectAdminById(Long recipeId);

    int increaseViewCount(Long recipeId);

    int increaseLikeCount(Long recipeId);

    int decreaseLikeCount(Long recipeId);

    int increaseFavoriteCount(Long recipeId);

    int decreaseFavoriteCount(Long recipeId);

    int increaseCommentCount(Long recipeId);

    int decreaseCommentCount(@Param("recipeId") Long recipeId, @Param("count") int count);

    RecipeReviewSummaryResponse selectReviewSummary();

    RecipeSearchIndexRecord selectSearchIndexById(Long recipeId);

    List<RecipeSearchIndexRecord> selectSearchableIndexBatch(@Param("afterId") Long afterId,
            @Param("limit") int limit);

    List<Long> selectIdsByAuthorId(@Param("authorId") Long authorId, @Param("afterId") Long afterId,
            @Param("limit") int limit);

    List<Long> selectIdsByCategoryId(@Param("categoryId") Long categoryId, @Param("afterId") Long afterId,
            @Param("limit") int limit);

    List<Long> selectBlockedAuthorIds(Long userId);

    List<Long> selectReportedRecipeIds(Long userId);
}
