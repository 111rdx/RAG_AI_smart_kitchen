package com.ruoyi.mapper;

import java.util.Collection;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserFollowMapper
{
    int insertIgnore(@Param("followerId") Long followerId, @Param("followedId") Long followedId);

    int delete(@Param("followerId") Long followerId, @Param("followedId") Long followedId);

    Set<Long> selectFollowedIds(@Param("followerId") Long followerId,
            @Param("followedIds") Collection<Long> followedIds);

    int countUserById(Long userId);
}
