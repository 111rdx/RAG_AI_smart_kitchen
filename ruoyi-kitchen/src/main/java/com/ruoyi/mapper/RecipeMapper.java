package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.entity.Recipe;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.domain.vo.RecipeReviewSummaryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RecipeMapper extends BaseMapper<Recipe>
{
    List<RecipeRecord> selectPublicList(@Param("query") RecipeQuery query);

    RecipeRecord selectPublicById(@Param("recipeId") Long recipeId);

    List<RecipeRecord> selectOwnerList(@Param("authorId") Long authorId, @Param("query") RecipeQuery query);

    RecipeRecord selectOwnerById(@Param("recipeId") Long recipeId, @Param("authorId") Long authorId);

    List<RecipeRecord> selectAdminList(@Param("query") RecipeQuery query);

    RecipeRecord selectAdminById(@Param("recipeId") Long recipeId);

    int increaseViewCount(@Param("recipeId") Long recipeId);

    RecipeReviewSummaryResponse selectReviewSummary();
}
