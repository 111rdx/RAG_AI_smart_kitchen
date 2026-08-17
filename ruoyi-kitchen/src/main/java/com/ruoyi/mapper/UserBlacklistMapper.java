package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.UserBlacklist;
import com.ruoyi.domain.vo.BlacklistUserResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface UserBlacklistMapper extends BaseMapper<UserBlacklist>
{
    int insertIgnore(@Param("userId") Long userId, @Param("blockedUserId") Long blockedUserId);

    int deleteByPair(@Param("userId") Long userId, @Param("blockedUserId") Long blockedUserId);

    boolean existsBlockedRelationship(@Param("firstUserId") Long firstUserId, @Param("secondUserId") Long secondUserId);

    List<BlacklistUserResponse> selectBlockedUsers(Long userId);
}
