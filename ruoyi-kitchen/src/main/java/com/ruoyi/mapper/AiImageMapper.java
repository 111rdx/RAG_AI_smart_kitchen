package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.FoodRecognition;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AiImageMapper extends BaseMapper<FoodRecognition> {
}
