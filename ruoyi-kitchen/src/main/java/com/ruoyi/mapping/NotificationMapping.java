package com.ruoyi.mapping;

import com.ruoyi.domain.entity.SystemNotification;
import com.ruoyi.domain.vo.UnreadSummaryResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** 系统通知对象映射。 */
@Mapper(componentModel = "spring")
public interface NotificationMapping
{
    @Mapping(target = "notificationId", ignore = true)
    @Mapping(target = "userId", ignore = true)
    @Mapping(target = "readFlag", ignore = true)
    @Mapping(target = "notificationType", source = "type")
    @Mapping(target = "createTime", ignore = true)
    SystemNotification toEntity(String type, String title, String content, String targetType, Long targetId);

    @Mapping(target = "conversationUnreadCount", source = "messageCount")
    @Mapping(target = "notificationUnreadCount", source = "notificationCount")
    @Mapping(target = "totalUnreadCount", expression = "java(messageCount + notificationCount)")
    UnreadSummaryResponse toUnreadSummary(Long messageCount, Long notificationCount);
}
