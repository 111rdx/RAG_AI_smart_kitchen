package com.mashang.mapping;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsRecipe;
import com.mashang.domain.vo.MsRecipeUserVo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsRecipeMapping {
    MsRecipeMapping INSTANCE = Mappers.getMapper(MsRecipeMapping.class);

    MsRecipeUserVo toUserVo(MsRecipe msRecipe);

    Page<MsRecipeUserVo> toUserPage(Page<MsRecipe> page);
}
