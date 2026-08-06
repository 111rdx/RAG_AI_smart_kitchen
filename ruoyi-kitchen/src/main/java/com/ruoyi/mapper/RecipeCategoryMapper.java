package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.RecipeCategory;
import com.ruoyi.domain.vo.RecipeCategoryResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RecipeCategoryMapper extends BaseMapper<RecipeCategory>
{
    List<RecipeCategoryResponse> selectEnabledList();

    List<RecipeCategoryResponse> selectAdminList();

    RecipeCategoryResponse selectAdminById(@Param("categoryId") Long categoryId);

    int countReferencedRecipes(@Param("categoryId") Long categoryId);
}
