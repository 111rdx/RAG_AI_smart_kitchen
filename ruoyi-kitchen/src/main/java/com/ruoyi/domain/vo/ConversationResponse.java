package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ConversationResponse
{
    private Long conversationId;
    private String conversationType;
    private String name;
    private String avatar;
    private Long ownerId;
    private String lastMessagePreview;
    private String lastMessageType;
    private LocalDateTime lastMessageTime;
    private Long unreadCount;
    private Integer memberCount;
}
