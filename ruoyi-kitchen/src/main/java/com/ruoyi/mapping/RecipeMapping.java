package com.ruoyi.mapping;

import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.domain.entity.Recipe;
import com.ruoyi.domain.vo.RecipeRecord;
import com.ruoyi.domain.vo.RecipeResponse;
import com.ruoyi.domain.vo.RecipeShareResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/** 菜谱领域对象映射。 */
@Mapper(componentModel = "spring")
public interface RecipeMapping
{
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "ingredientsJson", ignore = true)
    @Mapping(target = "stepsJson", ignore = true)
    @Mapping(target = "tagsJson", ignore = true)
    @Mapping(target = "recipeId", ignore = true)
    @Mapping(target = "authorId", ignore = true)
    @Mapping(target = "auditStatus", ignore = true)
    @Mapping(target = "publishStatus", ignore = true)
    @Mapping(target = "auditBy", ignore = true)
    @Mapping(target = "auditTime", ignore = true)
    @Mapping(target = "rejectReason", ignore = true)
    @Mapping(target = "delFlag", ignore = true)
    @Mapping(target = "likeCount", ignore = true)
    @Mapping(target = "favoriteCount", ignore = true)
    @Mapping(target = "commentCount", ignore = true)
    @Mapping(target = "viewCount", ignore = true)
    @Mapping(target = "publishedTime", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    void updateRecipe(RecipeSaveRequest source, @MappingTarget Recipe target);

    @Mapping(target = "ingredients", ignore = true)
    @Mapping(target = "steps", ignore = true)
    @Mapping(target = "tags", ignore = true)
    @Mapping(target = "liked", constant = "false")
    @Mapping(target = "favorited", constant = "false")
    RecipeResponse toResponse(RecipeRecord source);

    @Mapping(target = "sharePath", expression = "java(\"/recipes/\" + source.getRecipeId())")
    RecipeShareResponse toShareResponse(RecipeRecord source);
}
