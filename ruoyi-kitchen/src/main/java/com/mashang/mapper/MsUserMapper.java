package com.mashang.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.vo.MsUserVo;
import com.ruoyi.common.core.domain.entity.SysUser;
import org.apache.ibatis.annotations.Param;


public interface MsUserMapper extends BaseMapper<MsUser> {
    Page<MsUserVo> page(@Param("page")Page<MsUserVo> page,
                        @Param(Constants.WRAPPER) Wrapper<MsUserVo> wrapper);

    SysUser selectByPhone(@Param("phonenumber") String phone);

    int insert(SysUser user);
}
