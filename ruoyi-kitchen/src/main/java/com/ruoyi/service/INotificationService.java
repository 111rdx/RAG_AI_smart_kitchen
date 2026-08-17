package com.ruoyi.service;

import com.ruoyi.domain.vo.NotificationResponse;
import com.ruoyi.domain.vo.UnreadSummaryResponse;

import java.util.List;

public interface INotificationService
{
    void create(Long userId, String type, String title, String content, String targetType, Long targetId);
    void pushMessage(Long userId, Object payload);
    List<NotificationResponse> list(Long userId);
    void markRead(Long userId, Long notificationId);
    void markAllRead(Long userId);
    UnreadSummaryResponse unreadSummary(Long userId);
}
