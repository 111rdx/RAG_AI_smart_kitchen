package com.mashang.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.mashang.domain.entity.MsSign;
import com.mashang.domain.vo.MsSignVo;
import com.mashang.mapper.MsSignMapper;
import com.mashang.service.IMsSignService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class MsSignServiceImpl extends ServiceImpl<MsSignMapper, MsSign> implements IMsSignService {

    @Autowired
    private MsSignMapper msSignMapper;

    @Override
    public Page<MsSignVo> page(Long userId) {
        Page<MsSignVo> page = new Page<>(1, 5);
        QueryWrapper<MsSignVo> qw = new QueryWrapper<>();
        qw.eq("t1.user_id", userId);
        qw.eq("t1.del_flag", 0);
        qw.orderByDesc("t1.create_time");
        return msSignMapper.page(page,qw);
    }

    @Override
    public Integer getMonthSignDay(Long userId) {
        // 获取本月第一天、今天
        LocalDate now = LocalDate.now();
        LocalDate monthStart = now.withDayOfMonth(1);

        LambdaQueryWrapper<MsSign> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MsSign::getUserId, userId)
                .ge(MsSign::getSignDate, Date.from(monthStart.atStartOfDay(ZoneId.systemDefault()).toInstant()));

        // 查询本月所有打卡signDate，去重统计天数
        List<MsSign> list = baseMapper.selectList(wrapper);
        long distinctDay = list.stream()
                .map(MsSign::getSignDate)
                .distinct()
                .count();
        return (int) distinctDay;
    }


    @Override
    public Integer getContinueSignDay(Long userId) {
        LocalDate today = LocalDate.now();
        int continueCount = 0;

        // 查询该用户所有打卡日期，去重、倒序
        LambdaQueryWrapper<MsSign> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MsSign::getUserId, userId);
        wrapper.orderByDesc(MsSign::getSignDate);

        List<LocalDate> signDateList = baseMapper.selectList(wrapper).stream()
                .map(ms -> ms.getSignDate().toInstant().atZone(ZoneId.systemDefault()).toLocalDate())
                .distinct()
                .collect(Collectors.toList());

        if(signDateList.isEmpty()){
            return 0;
        }

        // 循环从今天往前一天一天比对，断了直接跳出
        for (int i = 0; ; i++) {
            LocalDate checkDay = today.minusDays(i);
            if (signDateList.contains(checkDay)) {
                continueCount++;
            } else {
                break;
            }
        }
        return continueCount;
    }
}
