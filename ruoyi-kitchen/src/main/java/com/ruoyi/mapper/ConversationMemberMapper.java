package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.ConversationMember;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ConversationMemberMapper extends BaseMapper<ConversationMember>
{
    ConversationMember selectMember(@Param("conversationId") Long conversationId, @Param("userId") Long userId);

    int updateLastRead(@Param("conversationId") Long conversationId, @Param("userId") Long userId,
            @Param("messageId") Long messageId);

    int countAdministrators(Long conversationId);

    int countActiveMembers(Long conversationId);
}
