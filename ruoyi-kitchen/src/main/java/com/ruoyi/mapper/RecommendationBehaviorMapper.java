package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.RecommendationBehavior;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RecommendationBehaviorMapper extends BaseMapper<RecommendationBehavior>
{
    List<RecommendationBehavior> selectRecentByUser(@Param("userId") Long userId,
            @Param("beginTime") LocalDateTime beginTime);

    int deleteBefore(@Param("expireTime") LocalDateTime expireTime);
}
