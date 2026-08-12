package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.ChatMessage;
import com.ruoyi.domain.vo.MessageResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage>
{
    List<MessageResponse> selectMessages(@Param("conversationId") Long conversationId, @Param("beforeId") Long beforeId);

    ChatMessage selectByClientMessage(@Param("senderId") Long senderId, @Param("clientMessageId") String clientMessageId);

    MessageResponse selectResponseById(Long messageId);

    int countMessagesBeforeRecipientReply(@Param("conversationId") Long conversationId, @Param("senderId") Long senderId,
            @Param("recipientId") Long recipientId);
}
