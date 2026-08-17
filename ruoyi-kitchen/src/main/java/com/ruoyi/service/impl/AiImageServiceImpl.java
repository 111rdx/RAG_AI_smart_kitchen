package com.ruoyi.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ruoyi.domain.entity.FoodRecognition;
import com.ruoyi.mapper.AiImageMapper;
import com.ruoyi.service.IAiImageService;
import org.springframework.stereotype.Service;

@Service
public class AiImageServiceImpl extends ServiceImpl<AiImageMapper, FoodRecognition> implements IAiImageService {
}
