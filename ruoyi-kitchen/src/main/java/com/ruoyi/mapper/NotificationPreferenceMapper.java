package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.NotificationPreference;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NotificationPreferenceMapper extends BaseMapper<NotificationPreference>
{
    int upsert(NotificationPreference preference);
}
