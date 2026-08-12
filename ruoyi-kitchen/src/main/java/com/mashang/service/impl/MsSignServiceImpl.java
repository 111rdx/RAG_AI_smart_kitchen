package com.mashang.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsSign;
import com.mashang.mapper.MsSignMapper;
import com.mashang.service.IMsSignService;
import org.springframework.stereotype.Service;

@Service
public class MsSignServiceImpl extends ServiceImpl<MsSignMapper, MsSign> implements IMsSignService {
}
