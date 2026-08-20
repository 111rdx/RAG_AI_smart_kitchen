package com.mashang.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.mashang.domain.entity.MsSign;
import com.mashang.domain.vo.MsSignVo;

public interface IMsSignService extends IService<MsSign> {

    Page<MsSignVo> page(Long userId);

    /**
     * 获取用户本月打卡天数
     * @param userId 用户id
     * @return 本月打卡天数
     */
    Integer getMonthSignDay(Long userId);

    /**
     * 获取用户连续打卡天数
     * @param userId 用户id
     * @return 连续打卡天数
     */
    Integer getContinueSignDay(Long userId);
}
