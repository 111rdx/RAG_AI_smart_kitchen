package com.mashang.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.query.MsUserQuery;
import com.mashang.domain.vo.MsUserVo;

public interface IMsUserService extends IService<MsUser> {
    Page<MsUserVo> page(MsUserQuery msUserQuery);
}
