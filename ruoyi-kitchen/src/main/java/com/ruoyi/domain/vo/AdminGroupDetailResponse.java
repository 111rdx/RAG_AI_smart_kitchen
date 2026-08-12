package com.ruoyi.domain.vo;

import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminGroupDetailResponse
{
    private Long conversationId;
    private String name;
    private String avatar;
    private Long ownerId;
    private Integer memberCount;
    private List<ConversationMemberResponse> members;
    private List<AnnouncementResponse> announcements;
}
