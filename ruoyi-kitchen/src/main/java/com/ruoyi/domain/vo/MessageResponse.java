package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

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
