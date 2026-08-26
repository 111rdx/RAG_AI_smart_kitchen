package com.mashang.mapping;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.create.MsFeedCreate;
import com.mashang.domain.entity.MsFeed;
import com.mashang.domain.vo.MsFeedUserVo;
import com.mashang.domain.vo.MsFeedVo;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

@Mapper
public interface MsFeedMapping {

    MsFeedMapping INSTANCE = Mappers.getMapper(MsFeedMapping.class);

    MsFeedVo toVo(MsFeed msFeed);

    Page<MsFeedVo> topage(Page<MsFeed> page);

    MsFeedUserVo toUserVo(MsFeed msFeed);

    Page<MsFeedUserVo> toUserPage(Page<MsFeed> page);

    MsFeed toCreate(MsFeedCreate msFeedCreate);

}
