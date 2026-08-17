package com.mashang.mapping;

import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.MsUserUserVo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsUserMapping {

    MsUserMapping INSTANCE = Mappers.getMapper(MsUserMapping.class);

    MsUserUserVo toUserVo(MsUser msUser);
}
