package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsFeed;
import com.mashang.mapper.MsFeedMapper;
import com.mashang.service.IMsFeedService;
import org.springframework.stereotype.Service;

@Service
public class MsFeedServiceImpl extends ServiceImpl<MsFeedMapper, MsFeed> implements IMsFeedService {
}
