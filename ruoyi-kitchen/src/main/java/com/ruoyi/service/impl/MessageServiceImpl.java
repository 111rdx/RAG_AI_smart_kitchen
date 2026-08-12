package com.ruoyi.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.domain.dto.AnnouncementRequest;
import com.ruoyi.domain.dto.CreateGroupRequest;
import com.ruoyi.domain.dto.SendMessageRequest;
import com.ruoyi.domain.entity.ChatMessage;
import com.ruoyi.domain.entity.Conversation;
import com.ruoyi.domain.entity.ConversationMember;
import com.ruoyi.domain.entity.GroupAnnouncement;
import com.ruoyi.domain.vo.*;
import com.ruoyi.enums.message.*;
import com.ruoyi.mapper.*;
import com.ruoyi.service.IMessageService;
import com.ruoyi.service.INotificationService;
import com.ruoyi.service.IUserPrivacyService;
import com.ruoyi.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements IMessageService
{
    private static final int MAX_ADMINISTRATORS = 3;
    private final ConversationMapper conversationMapper;
    private final ConversationMemberMapper memberMapper;
    private final ChatMessageMapper messageMapper;
    private final GroupAnnouncementMapper announcementMapper;
    private final RecipeMapper recipeMapper;
    private final FeedMapper feedMapper;
    private final SysUserMapper userMapper;
    private final INotificationService notificationService;
    private final IUserPrivacyService privacyService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPrivate(Long userId, Long recipientId)
    {
        if (userId.equals(recipientId)) throw new ServiceException("不能与自己发起私信");
        requireEnabledUser(recipientId);
        requireNoBlockedRelationship(userId, recipientId);
        String pairKey = pairKey(userId, recipientId);
        Conversation existing = conversationMapper.selectPrivateByPairKey(pairKey);
        if (existing != null) return existing.getConversationId();
        Conversation conversation = new Conversation();
        conversation.setConversationType(ConversationType.PRIVATE.getValue());
        conversation.setPrivatePairKey(pairKey);
        conversation.setStatus(ConversationStatus.NORMAL.getValue());
        conversationMapper.insert(conversation);
        insertMember(conversation.getConversationId(), userId, MemberRole.MEMBER.getValue());
        insertMember(conversation.getConversationId(), recipientId, MemberRole.MEMBER.getValue());
        return conversation.getConversationId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createGroup(Long userId, CreateGroupRequest request)
    {
        Set<Long> memberIds = uniqueMembers(request.getMemberIds(), userId);
        memberIds.forEach(this::requireEnabledUser);
        validateGroupMembers(userId, memberIds);
        Conversation group = new Conversation();
        group.setConversationType(ConversationType.GROUP.getValue());
        group.setGroupName(request.getName().trim());
        group.setGroupAvatar(trimToNull(request.getAvatar()));
        group.setOwnerId(userId);
        group.setStatus(ConversationStatus.NORMAL.getValue());
        conversationMapper.insert(group);
        insertMember(group.getConversationId(), userId, MemberRole.OWNER.getValue());
        for (Long memberId : memberIds)
        {
            insertMember(group.getConversationId(), memberId, MemberRole.MEMBER.getValue());
            notificationService.create(memberId, "GROUP_INVITE", "你已加入群聊", "你被邀请加入群聊“" + group.getGroupName() + "”",
                    "GROUP", group.getConversationId());
        }
        return group.getConversationId();
    }

    @Override
    public List<ConversationResponse> listConversations(Long userId, String type, String keyword)
    {
        if (StringUtils.isNotBlank(type) && !ConversationType.PRIVATE.matches(type) && !ConversationType.GROUP.matches(type))
        {
            throw new ServiceException("会话类型不合法");
        }
        return conversationMapper.selectConversations(userId, type, trimToNull(keyword));
    }

    @Override
    public List<MessageResponse> listMessages(Long userId, Long conversationId, Long beforeId)
    {
        requireActiveMember(conversationId, userId);
        return messageMapper.selectMessages(conversationId, beforeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageResponse send(Long userId, Long conversationId, SendMessageRequest request)
    {
        requireEnabledUser(userId);
        Conversation conversation = requireConversation(conversationId);
        requireActiveMember(conversationId, userId);
        ChatMessage duplicate = messageMapper.selectByClientMessage(userId, request.getClientMessageId());
        if (duplicate != null)
        {
            if (!conversationId.equals(duplicate.getConversationId())) throw new ServiceException("客户端消息ID已被使用");
            return messageMapper.selectResponseById(duplicate.getMessageId());
        }
        validateMessage(conversation, userId, request);
        ChatMessage message = new ChatMessage();
        message.setConversationId(conversationId);
        message.setSenderId(userId);
        message.setClientMessageId(request.getClientMessageId());
        message.setMessageType(request.getMessageType());
        message.setContent(trimToNull(request.getContent()));
        message.setTargetId(request.getTargetId());
        message.setStatus(MessageStatus.NORMAL.getValue());
        messageMapper.insert(message);
        conversation.setLastMessageId(message.getMessageId());
        conversation.setLastMessageTime(LocalDateTime.now());
        conversationMapper.updateById(conversation);
        MessageResponse response = messageMapper.selectResponseById(message.getMessageId());
        for (ConversationMemberResponse member : conversationMapper.selectMembers(conversationId))
        {
            if (!userId.equals(member.getUserId())) notificationService.pushMessage(member.getUserId(), response);
        }
        return response;
    }

    @Override
    public void markRead(Long userId, Long conversationId, Long messageId)
    {
        requireActiveMember(conversationId, userId);
        ChatMessage message = messageMapper.selectById(messageId);
        if (message == null || !conversationId.equals(message.getConversationId())) throw new ServiceException("消息不存在");
        memberMapper.updateLastRead(conversationId, userId, messageId);
    }

    @Override
    public List<ConversationMemberResponse> listMembers(Long userId, Long conversationId)
    {
        requireGroupMember(conversationId, userId);
        return conversationMapper.selectMembers(conversationId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addMembers(Long userId, Long conversationId, List<Long> memberIds)
    {
        requireGroupOperator(conversationId, userId);
        Set<Long> candidates = uniqueMembers(memberIds, null);
        List<Long> currentMemberIds = new ArrayList<>(conversationMapper.selectMembers(conversationId).stream()
                .map(ConversationMemberResponse::getUserId).toList());
        for (Long memberId : candidates)
        {
            requireEnabledUser(memberId);
            for (Long currentMemberId : currentMemberIds)
            {
                requireNoBlockedRelationship(currentMemberId, memberId);
            }
            ConversationMember member = memberMapper.selectMember(conversationId, memberId);
            boolean joined = false;
            if (member == null)
            {
                insertMember(conversationId, memberId, MemberRole.MEMBER.getValue());
                joined = true;
            }
            else if (ConversationMemberStatus.EXITED_OR_REMOVED.matches(member.getMemberStatus()))
            {
                memberMapper.update(null, new LambdaUpdateWrapper<ConversationMember>().eq(ConversationMember::getConversationId, conversationId)
                        .eq(ConversationMember::getUserId, memberId).set(ConversationMember::getMemberStatus,
                                ConversationMemberStatus.NORMAL.getValue()).set(ConversationMember::getMemberRole,
                                        MemberRole.MEMBER.getValue()));
                joined = true;
            }
            if (joined)
            {
                notificationService.create(memberId, "GROUP_INVITE", "你已加入群聊", "你被邀请加入群聊", "GROUP", conversationId);
                currentMemberIds.add(memberId);
            }
        }
    }

    @Override
    public void removeMember(Long userId, Long conversationId, Long memberId)
    {
        ConversationMember operator = requireGroupMember(conversationId, userId);
        ConversationMember target = requireGroupMember(conversationId, memberId);
        if (MemberRole.OWNER.matches(target.getMemberRole())) throw new ServiceException("不能移除群主");
        if (MemberRole.ADMIN.matches(operator.getMemberRole()) && !MemberRole.MEMBER.matches(target.getMemberRole()))
            throw new ServiceException("管理员只能移除普通成员");
        if (!MemberRole.OWNER.matches(operator.getMemberRole()) && !MemberRole.ADMIN.matches(operator.getMemberRole()))
            throw new ServiceException("仅群主或管理员可执行该操作");
        memberMapper.update(null, new LambdaUpdateWrapper<ConversationMember>().eq(ConversationMember::getConversationId, conversationId)
                .eq(ConversationMember::getUserId, memberId).set(ConversationMember::getMemberStatus,
                        ConversationMemberStatus.EXITED_OR_REMOVED.getValue()));
        notificationService.create(memberId, "GROUP_REMOVED", "你已被移出群聊", "你已被移出群聊", "GROUP", conversationId);
    }

    @Override
    public void leave(Long userId, Long conversationId)
    {
        ConversationMember member = requireGroupMember(conversationId, userId);
        if (MemberRole.OWNER.matches(member.getMemberRole())) throw new ServiceException("群主不能退出群聊，请先解散群组");
        memberMapper.update(null, new LambdaUpdateWrapper<ConversationMember>().eq(ConversationMember::getConversationId, conversationId)
                .eq(ConversationMember::getUserId, userId).set(ConversationMember::getMemberStatus,
                        ConversationMemberStatus.EXITED_OR_REMOVED.getValue()));
    }

    @Override
    public void changeAdministrator(Long userId, Long conversationId, Long memberId, boolean administrator)
    {
        requireOwner(conversationId, userId);
        ConversationMember target = requireGroupMember(conversationId, memberId);
        if (MemberRole.OWNER.matches(target.getMemberRole())) throw new ServiceException("不能修改群主角色");
        if (administrator && !MemberRole.ADMIN.matches(target.getMemberRole())
                && memberMapper.countAdministrators(conversationId) >= MAX_ADMINISTRATORS)
        {
            throw new ServiceException("最多设置3名管理员");
        }
        memberMapper.update(null, new LambdaUpdateWrapper<ConversationMember>().eq(ConversationMember::getConversationId, conversationId)
                .eq(ConversationMember::getUserId, memberId).set(ConversationMember::getMemberRole,
                        administrator ? MemberRole.ADMIN.getValue() : MemberRole.MEMBER.getValue()));
    }

    @Override
    public List<AnnouncementResponse> listAnnouncements(Long userId, Long conversationId)
    {
        requireGroupMember(conversationId, userId);
        return announcementMapper.selectAnnouncements(conversationId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAnnouncement(Long userId, Long conversationId, AnnouncementRequest request)
    {
        requireGroupOperator(conversationId, userId);
        GroupAnnouncement announcement = new GroupAnnouncement();
        announcement.setConversationId(conversationId);
        announcement.setAuthorId(userId);
        announcement.setTitle(request.getTitle().trim());
        announcement.setContent(request.getContent().trim());
        announcement.setPinned(request.getPinned());
        announcementMapper.insert(announcement);
        for (ConversationMemberResponse member : conversationMapper.selectMembers(conversationId))
        {
            if (!userId.equals(member.getUserId()))
            {
                notificationService.create(member.getUserId(), "GROUP_ANNOUNCEMENT", "群公告：" + announcement.getTitle(),
                        announcement.getContent(), "GROUP_ANNOUNCEMENT", announcement.getAnnouncementId());
            }
        }
        return announcement.getAnnouncementId();
    }

    @Override
    public void updateAnnouncement(Long userId, Long conversationId, Long announcementId, AnnouncementRequest request)
    {
        requireGroupOperator(conversationId, userId);
        GroupAnnouncement announcement = requireAnnouncement(conversationId, announcementId);
        announcement.setTitle(request.getTitle().trim());
        announcement.setContent(request.getContent().trim());
        announcement.setPinned(request.getPinned());
        announcementMapper.updateById(announcement);
    }

    @Override
    public void deleteAnnouncement(Long userId, Long conversationId, Long announcementId)
    {
        requireGroupOperator(conversationId, userId);
        requireAnnouncement(conversationId, announcementId);
        announcementMapper.deleteById(announcementId);
    }

    @Override
    public void markAnnouncementRead(Long userId, Long conversationId, Long announcementId)
    {
        requireGroupMember(conversationId, userId);
        requireAnnouncement(conversationId, announcementId);
        announcementMapper.insertReadIgnore(announcementId, userId);
    }

    @Override
    public List<ConversationResponse> listAdminGroups(String keyword)
    {
        return conversationMapper.selectAdminGroups(trimToNull(keyword));
    }

    @Override
    public AdminGroupDetailResponse getAdminGroup(Long conversationId)
    {
        Conversation group = requireGroup(conversationId);
        AdminGroupDetailResponse response = new AdminGroupDetailResponse();
        response.setConversationId(group.getConversationId());
        response.setName(group.getGroupName());
        response.setAvatar(group.getGroupAvatar());
        response.setOwnerId(group.getOwnerId());
        response.setMemberCount(memberMapper.countActiveMembers(conversationId));
        response.setMembers(conversationMapper.selectMembers(conversationId));
        response.setAnnouncements(announcementMapper.selectAnnouncements(conversationId));
        return response;
    }

    @Override
    public void disbandByOwner(Long userId, Long conversationId)
    {
        requireOwner(conversationId, userId);
        disband(userId, conversationId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disband(Long operatorId, Long conversationId)
    {
        Conversation group = requireGroup(conversationId);
        group.setStatus(ConversationStatus.DISBANDED.getValue());
        conversationMapper.updateById(group);
        for (ConversationMemberResponse member : conversationMapper.selectMembers(conversationId))
        {
            if (!operatorId.equals(member.getUserId()))
            {
                notificationService.create(member.getUserId(), "GROUP_DISBANDED", "群聊已解散", "群聊“" + group.getGroupName() + "”已解散",
                        "GROUP", conversationId);
            }
        }
    }

    private void validateMessage(Conversation conversation, Long userId, SendMessageRequest request)
    {
        if (!MessageType.TEXT.matches(request.getMessageType()) && !MessageType.IMAGE.matches(request.getMessageType())
                && !MessageType.RECIPE_CARD.matches(request.getMessageType()) && !MessageType.FEED_CARD.matches(request.getMessageType()))
        {
            throw new ServiceException("消息类型不支持");
        }
        if ((MessageType.TEXT.matches(request.getMessageType()) || MessageType.IMAGE.matches(request.getMessageType()))
                && StringUtils.isBlank(request.getContent())) throw new ServiceException("消息内容不能为空");
        if (MessageType.RECIPE_CARD.matches(request.getMessageType()))
        {
            if (request.getTargetId() == null || recipeMapper.selectPublicById(request.getTargetId()) == null)
                throw new ServiceException("分享菜谱不存在或暂未公开");
        }
        if (MessageType.FEED_CARD.matches(request.getMessageType()))
        {
            if (request.getTargetId() == null || feedMapper.selectPublicById(request.getTargetId()) == null)
                throw new ServiceException("分享动态不存在或暂未公开");
        }
        if (ConversationType.PRIVATE.matches(conversation.getConversationType()))
        {
            Long recipientId = conversationMapper.selectMembers(conversation.getConversationId()).stream()
                    .map(ConversationMemberResponse::getUserId).filter(id -> !userId.equals(id)).findFirst()
                    .orElseThrow(() -> new ServiceException("私信会话成员异常"));
            requireNoBlockedRelationship(userId, recipientId);
            if (messageMapper.countMessagesBeforeRecipientReply(conversation.getConversationId(), userId, recipientId) > 0)
            {
                throw new ServiceException("对方回复前只能发送一条私信");
            }
        }
    }

    private Conversation requireConversation(Long conversationId)
    {
        Conversation conversation = conversationMapper.selectById(conversationId);
        if (conversation == null || !ConversationStatus.NORMAL.matches(conversation.getStatus())) throw new ServiceException("会话不存在或已解散");
        return conversation;
    }

    private Conversation requireGroup(Long conversationId)
    {
        Conversation conversation = requireConversation(conversationId);
        if (!ConversationType.GROUP.matches(conversation.getConversationType())) throw new ServiceException("该会话不是群聊");
        return conversation;
    }

    private ConversationMember requireActiveMember(Long conversationId, Long userId)
    {
        requireConversation(conversationId);
        ConversationMember member = memberMapper.selectMember(conversationId, userId);
        if (member == null || !ConversationMemberStatus.NORMAL.matches(member.getMemberStatus())) throw new ServiceException("不在该会话中");
        return member;
    }

    private ConversationMember requireGroupMember(Long conversationId, Long userId)
    {
        requireGroup(conversationId);
        return requireActiveMember(conversationId, userId);
    }

    private void requireGroupOperator(Long conversationId, Long userId)
    {
        ConversationMember member = requireGroupMember(conversationId, userId);
        if (!MemberRole.OWNER.matches(member.getMemberRole()) && !MemberRole.ADMIN.matches(member.getMemberRole()))
            throw new ServiceException("仅群主或管理员可执行该操作");
    }

    private void requireOwner(Long conversationId, Long userId)
    {
        ConversationMember member = requireGroupMember(conversationId, userId);
        if (!MemberRole.OWNER.matches(member.getMemberRole())) throw new ServiceException("仅群主可执行该操作");
    }

    private GroupAnnouncement requireAnnouncement(Long conversationId, Long announcementId)
    {
        GroupAnnouncement announcement = announcementMapper.selectById(announcementId);
        if (announcement == null || !conversationId.equals(announcement.getConversationId())) throw new ServiceException("群公告不存在");
        return announcement;
    }

    private void insertMember(Long conversationId, Long userId, String role)
    {
        ConversationMember member = new ConversationMember();
        member.setConversationId(conversationId);
        member.setUserId(userId);
        member.setMemberRole(role);
        member.setMemberStatus(ConversationMemberStatus.NORMAL.getValue());
        memberMapper.insert(member);
    }

    private Set<Long> uniqueMembers(List<Long> memberIds, Long excludedId)
    {
        Set<Long> result = new LinkedHashSet<>();
        for (Long memberId : memberIds)
        {
            if (memberId == null) throw new ServiceException("成员ID不合法");
            if (!memberId.equals(excludedId)) result.add(memberId);
        }
        return result;
    }

    private void requireEnabledUser(Long userId)
    {
        SysUser user = userMapper.selectUserById(userId);
        if (user == null || !"0".equals(user.getStatus())) throw new ServiceException("用户不存在或已被禁用");
    }

    private void requireNoBlockedRelationship(Long firstUserId, Long secondUserId)
    {
        if (privacyService.hasBlockedRelationship(firstUserId, secondUserId))
        {
            throw new ServiceException("双方存在黑名单关系，不能发起该操作");
        }
    }

    private void validateGroupMembers(Long ownerId, Set<Long> memberIds)
    {
        List<Long> participants = new ArrayList<>();
        participants.add(ownerId);
        for (Long memberId : memberIds)
        {
            for (Long participantId : participants)
            {
                requireNoBlockedRelationship(participantId, memberId);
            }
            participants.add(memberId);
        }
    }

    private String pairKey(Long firstUserId, Long secondUserId)
    {
        return firstUserId < secondUserId ? firstUserId + ":" + secondUserId : secondUserId + ":" + firstUserId;
    }

    private String trimToNull(String value)
    {
        if (StringUtils.isBlank(value)) return null;
        return value.trim();
    }
}
