package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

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
