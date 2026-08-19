package com.mashang.mapping;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.MsUserUserVo;
import com.mashang.domain.vo.MsUserVo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsUserMapping {

    MsUserMapping INSTANCE = Mappers.getMapper(MsUserMapping.class);

    MsUserUserVo toUserVo(MsUser msUser);

    MsUserVo toVo(MsUser msUser);

    Page<MsUserVo> page(Page<MsUser> msUserPage);
}
