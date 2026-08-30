package com.mashang.mapping;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.MsUserDetail;
import com.mashang.domain.vo.MsUserUserVo;
import com.mashang.domain.vo.MsUserVo;
import com.ruoyi.common.core.domain.entity.SysUser;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface MsUserMapping {

    MsUserMapping INSTANCE = Mappers.getMapper(MsUserMapping.class);

    MsUserUserVo toUserVo(SysUser sysUser);

    MsUserVo toVo(SysUser sysUser);

    MsUserDetail toDetail(SysUser sysUser);

    List<MsUserVo> toVoList(List<SysUser> sysUserList);

    Page<MsUserVo> page(Page<SysUser> msUserPage);
}
