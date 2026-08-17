package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.ContentInteraction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Mapper
public interface ContentInteractionMapper extends BaseMapper<ContentInteraction>
{
    int insertIgnore(@Param("userId") Long userId, @Param("targetType") String targetType,
            @Param("targetId") Long targetId, @Param("actionType") String actionType);

    int deleteByUserAndTarget(@Param("userId") Long userId, @Param("targetType") String targetType,
            @Param("targetId") Long targetId, @Param("actionType") String actionType);

    Set<Long> selectTargetIds(@Param("userId") Long userId, @Param("targetType") String targetType,
            @Param("actionType") String actionType, @Param("targetIds") Collection<Long> targetIds);

    List<ContentInteraction> selectByUser(@Param("userId") Long userId);
}
