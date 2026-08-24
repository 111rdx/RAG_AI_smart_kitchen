package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsPunish;
import com.mashang.mapper.MsPunishMapper;
import com.mashang.service.IMsPunishService;
import org.springframework.stereotype.Service;

@Service
public class MsPunishServiceImpl extends ServiceImpl<MsPunishMapper, MsPunish> implements IMsPunishService {
}
