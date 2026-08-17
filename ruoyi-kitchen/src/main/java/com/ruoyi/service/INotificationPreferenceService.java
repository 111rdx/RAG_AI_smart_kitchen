package com.ruoyi.service;

import com.ruoyi.domain.dto.NotificationPreferenceRequest;
import com.ruoyi.domain.vo.NotificationPreferenceResponse;

public interface INotificationPreferenceService
{
    NotificationPreferenceResponse get(Long userId);
    void update(Long userId, NotificationPreferenceRequest request);
    boolean allowsNotification(Long userId, String notificationType);
    boolean allowsPush(Long userId, String notificationType);
    boolean allowsMessagePush(Long userId);
}
