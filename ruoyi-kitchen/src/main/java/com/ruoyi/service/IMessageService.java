package com.ruoyi.service;

import com.ruoyi.domain.dto.AnnouncementRequest;
import com.ruoyi.domain.dto.CreateGroupRequest;
import com.ruoyi.domain.dto.SendMessageRequest;
import com.ruoyi.domain.vo.AnnouncementResponse;
import com.ruoyi.domain.vo.ConversationMemberResponse;
import com.ruoyi.domain.vo.ConversationResponse;
import com.ruoyi.domain.vo.MessageResponse;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public interface IMessageService
{
    Long createPrivate(Long userId, Long recipientId);
    Long createGroup(Long userId, CreateGroupRequest request);
    List<ConversationResponse> listConversations(Long userId, String type, String keyword);
    List<MessageResponse> listMessages(Long userId, Long conversationId, Long beforeId);
    MessageResponse send(Long userId, Long conversationId, SendMessageRequest request);
    void markRead(Long userId, Long conversationId, Long messageId);
    List<ConversationMemberResponse> listMembers(Long userId, Long conversationId);
    void addMembers(Long userId, Long conversationId, List<Long> memberIds);
    void removeMember(Long userId, Long conversationId, Long memberId);
    void leave(Long userId, Long conversationId);
    void changeAdministrator(Long userId, Long conversationId, Long memberId, boolean administrator);
    List<AnnouncementResponse> listAnnouncements(Long userId, Long conversationId);
    Long createAnnouncement(Long userId, Long conversationId, AnnouncementRequest request);
    void updateAnnouncement(Long userId, Long conversationId, Long announcementId, AnnouncementRequest request);
    void deleteAnnouncement(Long userId, Long conversationId, Long announcementId);
    void markAnnouncementRead(Long userId, Long conversationId, Long announcementId);
    List<ConversationResponse> listAdminGroups(String keyword);
    com.ruoyi.domain.vo.AdminGroupDetailResponse getAdminGroup(Long conversationId);
    void disbandByOwner(Long userId, Long conversationId);
    void disband(Long operatorId, Long conversationId);
}
