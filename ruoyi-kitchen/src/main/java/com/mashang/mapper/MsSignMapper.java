package com.mashang.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.mashang.domain.entity.MsSign;
import com.mashang.domain.vo.MsSignVo;
import org.apache.ibatis.annotations.Param;


public interface MsSignMapper extends BaseMapper<MsSign> {
    Page<MsSignVo> page(@Param("page")Page<MsSignVo> page,
                        @Param(Constants.WRAPPER) Wrapper<MsSignVo> wrapper);
}
