package com.mashang.mapping;

import com.mashang.domain.create.MsSignCreate;
import com.mashang.domain.entity.MsSign;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsSignMapping {
    MsSignMapping INSTANCE = Mappers.getMapper(MsSignMapping.class);

    MsSign toCreate(MsSignCreate msSignCreate);
}
