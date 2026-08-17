package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.Conversation;
import com.ruoyi.domain.vo.ConversationMemberResponse;
import com.ruoyi.domain.vo.ConversationResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ConversationMapper extends BaseMapper<Conversation>
{
    Conversation selectPrivateByPairKey(String pairKey);

    List<ConversationResponse> selectConversations(@Param("userId") Long userId, @Param("type") String type,
            @Param("keyword") String keyword);

    List<ConversationMemberResponse> selectMembers(Long conversationId);

    List<ConversationResponse> selectAdminGroups(@Param("keyword") String keyword);

    Long countUnreadMessages(@Param("userId") Long userId);
}
