package com.ruoyi.mapping;

import com.ruoyi.domain.dto.NotificationPreferenceRequest;
import com.ruoyi.domain.entity.NotificationPreference;
import com.ruoyi.domain.vo.NotificationPreferenceResponse;
import com.ruoyi.enums.notification.NotificationSwitch;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

/** 通知偏好对象映射。 */
@Mapper(componentModel = "spring")
public interface NotificationPreferenceMapping
{
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "pushEnabled", qualifiedByName = "toSwitchValue")
    @Mapping(target = "messageEnabled", qualifiedByName = "toSwitchValue")
    @Mapping(target = "likeEnabled", qualifiedByName = "toSwitchValue")
    @Mapping(target = "commentEnabled", qualifiedByName = "toSwitchValue")
    NotificationPreference toEntity(NotificationPreferenceRequest source);

    @Mapping(target = "pushEnabled", qualifiedByName = "toEnabled")
    @Mapping(target = "messageEnabled", qualifiedByName = "toEnabled")
    @Mapping(target = "likeEnabled", qualifiedByName = "toEnabled")
    @Mapping(target = "commentEnabled", qualifiedByName = "toEnabled")
    NotificationPreferenceResponse toResponse(NotificationPreference source);

    @Named("toSwitchValue")
    default String toSwitchValue(Boolean enabled)
    {
        return Boolean.TRUE.equals(enabled) ? NotificationSwitch.ENABLED.getValue() : NotificationSwitch.DISABLED.getValue();
    }

    @Named("toEnabled")
    default Boolean toEnabled(String value)
    {
        return value == null || NotificationSwitch.ENABLED.matches(value);
    }
}
