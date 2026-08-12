package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_message")
public class ChatMessage
{
    @TableId(value = "message_id", type = IdType.AUTO)
    private Long messageId;
    private Long conversationId;
    private Long senderId;
    private String clientMessageId;
    private String messageType;
    private String content;
    private Long targetId;
    private String status;
    private LocalDateTime createTime;
}
