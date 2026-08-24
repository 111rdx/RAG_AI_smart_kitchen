package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsRecipe;
import com.mashang.mapper.MsRecipeMapper;
import com.mashang.service.IMsRecipeService;
import org.springframework.stereotype.Service;

@Service
public class MsRecipeServiceImpl extends ServiceImpl<MsRecipeMapper, MsRecipe> implements IMsRecipeService {
}
