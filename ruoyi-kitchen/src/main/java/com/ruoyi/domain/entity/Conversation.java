package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_conversation")
public class Conversation
{
    @TableId(value = "conversation_id", type = IdType.AUTO)
    private Long conversationId;
    private String conversationType;
    private String privatePairKey;
    private String groupName;
    private String groupAvatar;
    private Long ownerId;
    private String status;
    private Long lastMessageId;
    private LocalDateTime lastMessageTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
