package com.ruoyi.service.impl;

import com.ruoyi.domain.dto.NotificationPreferenceRequest;
import com.ruoyi.domain.entity.NotificationPreference;
import com.ruoyi.domain.vo.NotificationPreferenceResponse;
import com.ruoyi.enums.notification.NotificationSwitch;
import com.ruoyi.enums.notification.NotificationType;
import com.ruoyi.mapper.NotificationPreferenceMapper;
import com.ruoyi.mapping.NotificationPreferenceMapping;
import com.ruoyi.service.INotificationPreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class NotificationPreferenceServiceImpl implements INotificationPreferenceService
{
    private final NotificationPreferenceMapper preferenceMapper;
    private final NotificationPreferenceMapping preferenceMapping;

    @Override
    public NotificationPreferenceResponse get(Long userId)
    {
        return toResponse(preferenceMapper.selectById(userId));
    }

    @Override
    public void update(Long userId, NotificationPreferenceRequest request)
    {
        NotificationPreference preference = preferenceMapping.toEntity(request);
        preference.setUserId(userId);
        preferenceMapper.upsert(preference);
    }

    @Override
    public boolean allowsNotification(Long userId, String notificationType)
    {
        return isCategoryEnabled(preferenceMapper.selectById(userId), NotificationType.categoryOf(notificationType));
    }

    @Override
    public boolean allowsPush(Long userId, String notificationType)
    {
        NotificationPreference preference = preferenceMapper.selectById(userId);
        return isEnabled(preference == null ? null : preference.getPushEnabled())
                && isCategoryEnabled(preference, NotificationType.categoryOf(notificationType));
    }

    @Override
    public boolean allowsMessagePush(Long userId)
    {
        NotificationPreference preference = preferenceMapper.selectById(userId);
        return isEnabled(preference == null ? null : preference.getPushEnabled())
                && isEnabled(preference == null ? null : preference.getMessageEnabled());
    }

    private boolean isCategoryEnabled(NotificationPreference preference, NotificationType.Category category)
    {
        if (preference == null) return true;
        return switch (category)
        {
            case LIKE -> isEnabled(preference.getLikeEnabled());
            case COMMENT -> isEnabled(preference.getCommentEnabled());
            case MESSAGE -> isEnabled(preference.getMessageEnabled());
            case SYSTEM -> true;
        };
    }

    private NotificationPreferenceResponse toResponse(NotificationPreference preference)
    {
        return preferenceMapping.toResponse(preference == null ? new NotificationPreference() : preference);
    }

    private boolean isEnabled(String value)
    {
        return value == null || NotificationSwitch.ENABLED.matches(value);
    }
}
