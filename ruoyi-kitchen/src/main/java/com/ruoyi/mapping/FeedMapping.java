package com.ruoyi.mapping;

import com.ruoyi.domain.vo.FeedRecipeResponse;
import com.ruoyi.domain.vo.FeedRecord;
import com.ruoyi.domain.vo.FeedResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** 动态领域对象映射。 */
@Mapper(componentModel = "spring")
public interface FeedMapping
{
    @Mapping(target = "media", ignore = true)
    @Mapping(target = "topics", ignore = true)
    @Mapping(target = "liked", ignore = true)
    @Mapping(target = "favorited", ignore = true)
    @Mapping(target = "following", ignore = true)
    @Mapping(target = "recipe", ignore = true)
    FeedResponse toResponse(FeedRecord source);

    @Mapping(target = "title", source = "recipeTitle")
    @Mapping(target = "coverUrl", source = "recipeCoverUrl")
    @Mapping(target = "difficulty", source = "recipeDifficulty")
    @Mapping(target = "cookMinutes", source = "recipeCookMinutes")
    FeedRecipeResponse toRecipeResponse(FeedRecord source);
}
