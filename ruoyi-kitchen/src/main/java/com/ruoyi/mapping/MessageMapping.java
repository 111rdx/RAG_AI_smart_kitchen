package com.ruoyi.mapping;

import com.ruoyi.domain.dto.AnnouncementRequest;
import com.ruoyi.domain.dto.CreateGroupRequest;
import com.ruoyi.domain.dto.SendMessageRequest;
import com.ruoyi.domain.entity.ChatMessage;
import com.ruoyi.domain.entity.Conversation;
import com.ruoyi.domain.entity.GroupAnnouncement;
import com.ruoyi.domain.vo.AdminGroupDetailResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/** 消息与群组对象映射。 */
@Mapper(componentModel = "spring")
public interface MessageMapping
{
    @Mapping(target = "conversationId", ignore = true)
    @Mapping(target = "conversationType", ignore = true)
    @Mapping(target = "privatePairKey", ignore = true)
    @Mapping(target = "groupName", source = "name")
    @Mapping(target = "groupAvatar", source = "avatar")
    @Mapping(target = "ownerId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "lastMessageId", ignore = true)
    @Mapping(target = "lastMessageTime", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    Conversation toGroup(CreateGroupRequest source);

    @Mapping(target = "messageId", ignore = true)
    @Mapping(target = "conversationId", ignore = true)
    @Mapping(target = "senderId", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    ChatMessage toMessage(SendMessageRequest source);

    @Mapping(target = "announcementId", ignore = true)
    @Mapping(target = "conversationId", ignore = true)
    @Mapping(target = "authorId", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    GroupAnnouncement toAnnouncement(AnnouncementRequest source);

    @Mapping(target = "announcementId", ignore = true)
    @Mapping(target = "conversationId", ignore = true)
    @Mapping(target = "authorId", ignore = true)
    @Mapping(target = "createTime", ignore = true)
    @Mapping(target = "updateTime", ignore = true)
    void updateAnnouncement(AnnouncementRequest source, @MappingTarget GroupAnnouncement target);

    @Mapping(target = "name", source = "groupName")
    @Mapping(target = "avatar", source = "groupAvatar")
    @Mapping(target = "memberCount", ignore = true)
    @Mapping(target = "members", ignore = true)
    @Mapping(target = "announcements", ignore = true)
    AdminGroupDetailResponse toAdminGroupDetail(Conversation source);
}
