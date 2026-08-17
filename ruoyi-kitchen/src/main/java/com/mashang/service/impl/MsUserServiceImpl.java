package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsUser;
import com.mashang.mapper.MsUserMapper;
import com.mashang.service.IMsUserService;
import org.springframework.stereotype.Service;

@Service
public class MsUserServiceImpl extends ServiceImpl<MsUserMapper, MsUser> implements IMsUserService {
}
