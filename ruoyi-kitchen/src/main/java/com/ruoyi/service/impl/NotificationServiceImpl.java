package com.ruoyi.service.impl;

import com.ruoyi.domain.entity.SystemNotification;
import com.ruoyi.domain.vo.NotificationResponse;
import com.ruoyi.domain.vo.UnreadSummaryResponse;
import com.ruoyi.event.UserPushEvent;
import com.ruoyi.mapper.ConversationMapper;
import com.ruoyi.mapper.SystemNotificationMapper;
import com.ruoyi.service.INotificationPreferenceService;
import com.ruoyi.service.INotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements INotificationService
{
    private final SystemNotificationMapper notificationMapper;
    private final ConversationMapper conversationMapper;
    private final INotificationPreferenceService preferenceService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Long userId, String type, String title, String content, String targetType, Long targetId)
    {
        if (!preferenceService.allowsNotification(userId, type)) return;
        SystemNotification notification = new SystemNotification();
        notification.setUserId(userId);
        notification.setNotificationType(type);
        notification.setTitle(limit(title, 100));
        notification.setContent(limit(content, 1000));
        notification.setTargetType(targetType);
        notification.setTargetId(targetId);
        notification.setReadFlag("0");
        notificationMapper.insert(notification);
        if (preferenceService.allowsPush(userId, type))
        {
            eventPublisher.publishEvent(new UserPushEvent(userId, "/queue/notifications", notification));
        }
    }

    @Override
    public void pushMessage(Long userId, Object payload)
    {
        if (preferenceService.allowsMessagePush(userId))
        {
            eventPublisher.publishEvent(new UserPushEvent(userId, "/queue/messages", payload));
        }
    }

    @Override
    public List<NotificationResponse> list(Long userId)
    {
        return notificationMapper.selectByUserId(userId);
    }

    @Override
    public void markRead(Long userId, Long notificationId)
    {
        notificationMapper.markRead(notificationId, userId);
    }

    @Override
    public void markAllRead(Long userId)
    {
        notificationMapper.markAllRead(userId);
    }

    @Override
    public UnreadSummaryResponse unreadSummary(Long userId)
    {
        long messageCount = valueOrZero(conversationMapper.countUnreadMessages(userId));
        long notificationCount = valueOrZero(notificationMapper.countUnread(userId));
        UnreadSummaryResponse response = new UnreadSummaryResponse();
        response.setConversationUnreadCount(messageCount);
        response.setNotificationUnreadCount(notificationCount);
        response.setTotalUnreadCount(messageCount + notificationCount);
        return response;
    }

    private long valueOrZero(Long value)
    {
        return value == null ? 0L : value;
    }

    private String limit(String value, int maxLength)
    {
        if (value == null) return "";
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
