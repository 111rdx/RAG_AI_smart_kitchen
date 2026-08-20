package com.mashang.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsUser;
import com.mashang.domain.query.MsUserQuery;
import com.mashang.domain.vo.MsUserVo;
import com.mashang.mapper.MsUserMapper;
import com.mashang.service.IMsUserService;
import com.ruoyi.system.mapper.SysUserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class MsUserServiceImpl extends ServiceImpl<MsUserMapper, MsUser> implements IMsUserService {

    @Autowired
    private MsUserMapper msUserMapper;

    @Override
    public Page<MsUserVo> page(MsUserQuery msUserQuery) {
        Page<MsUserVo> page = new Page<>();
        QueryWrapper<MsUserVo> qw = new QueryWrapper<>();
        qw.like(StringUtils.isNotEmpty(msUserQuery.getNickName()),"t1.nick_name",msUserQuery.getNickName());
        qw.like(StringUtils.isNotEmpty(msUserQuery.getPhonenumber()),"t1.phonenumber",msUserQuery.getPhonenumber());
        qw.orderByDesc("t1.create_time");
        return msUserMapper.page(page,qw);
    }
}
