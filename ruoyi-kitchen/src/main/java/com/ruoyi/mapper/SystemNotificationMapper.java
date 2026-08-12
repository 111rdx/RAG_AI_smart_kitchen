package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.SystemNotification;
import com.ruoyi.domain.vo.NotificationResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SystemNotificationMapper extends BaseMapper<SystemNotification>
{
    List<NotificationResponse> selectByUserId(Long userId);

    int markRead(@Param("notificationId") Long notificationId, @Param("userId") Long userId);

    int markAllRead(Long userId);

    Long countUnread(Long userId);
}
