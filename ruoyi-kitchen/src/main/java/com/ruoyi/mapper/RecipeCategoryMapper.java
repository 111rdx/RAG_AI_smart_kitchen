package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.RecipeCategory;
import com.ruoyi.domain.vo.RecipeCategoryResponse;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface RecipeCategoryMapper extends BaseMapper<RecipeCategory>
{
    List<RecipeCategoryResponse> selectEnabledList();

    List<RecipeCategoryResponse> selectAdminList();

    RecipeCategoryResponse selectAdminById(Long categoryId);

    int countReferencedRecipes(Long categoryId);

    int deleteIfUnreferenced(Long categoryId);
}
