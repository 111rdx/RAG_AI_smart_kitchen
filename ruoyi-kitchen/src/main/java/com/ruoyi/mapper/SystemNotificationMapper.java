package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.SystemNotification;
import com.ruoyi.domain.vo.NotificationResponse;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SystemNotificationMapper extends BaseMapper<SystemNotification>
{
    List<NotificationResponse> selectByUserId(Long userId);

    int markRead(@Param("notificationId") Long notificationId, @Param("userId") Long userId);

    int markAllRead(Long userId);

    Long countUnread(Long userId);
}
