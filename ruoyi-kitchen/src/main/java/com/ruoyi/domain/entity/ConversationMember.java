package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_conversation_member")
public class ConversationMember
{
    private Long conversationId;
    private Long userId;
    private String memberRole;
    private String memberStatus;
    private Long lastReadMessageId;
    private LocalDateTime joinedTime;
    private LocalDateTime updateTime;
}
