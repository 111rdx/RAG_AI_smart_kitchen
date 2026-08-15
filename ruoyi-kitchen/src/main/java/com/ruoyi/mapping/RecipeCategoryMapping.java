package com.ruoyi.mapping;

import com.ruoyi.domain.dto.RecipeCategoryRequest;
import com.ruoyi.domain.entity.RecipeCategory;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/** 菜谱分类对象映射。 */
@Mapper(componentModel = "spring")
public interface RecipeCategoryMapping
{
    @Mapping(target = "categoryId", ignore = true)
    @Mapping(target = "parentId", ignore = true)
    @Mapping(target = "categoryCode", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    void updateEntity(RecipeCategoryRequest source, @MappingTarget RecipeCategory target);
}
