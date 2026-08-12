package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class MessageResponse
{
    private Long messageId;
    private Long conversationId;
    private Long senderId;
    private String senderName;
    private String senderAvatar;
    private String messageType;
    private String content;
    private Long targetId;
    private String status;
    private LocalDateTime createTime;
}
