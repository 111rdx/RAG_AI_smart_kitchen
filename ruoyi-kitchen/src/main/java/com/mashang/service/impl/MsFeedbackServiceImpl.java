package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsFeedback;
import com.mashang.mapper.MsFeedbackMapper;
import com.mashang.service.IMsFeedbackService;
import org.springframework.stereotype.Service;

@Service
public class MsFeedbackServiceImpl extends ServiceImpl<MsFeedbackMapper, MsFeedback> implements IMsFeedbackService {
}
