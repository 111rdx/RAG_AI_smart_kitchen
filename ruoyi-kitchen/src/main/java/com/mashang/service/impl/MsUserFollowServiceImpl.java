package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsUserFollow;
import com.mashang.mapper.MsUserFollowMapper;
import com.mashang.service.IMsUserFollowService;
import org.springframework.stereotype.Service;

@Service
public class MsUserFollowServiceImpl extends ServiceImpl<MsUserFollowMapper, MsUserFollow> implements IMsUserFollowService {
}
