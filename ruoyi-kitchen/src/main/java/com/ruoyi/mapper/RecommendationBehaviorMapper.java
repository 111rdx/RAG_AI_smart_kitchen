package com.ruoyi.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.domain.entity.RecommendationBehavior;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;
import com.ruoyi.domain.vo.HotSearchResponse;
import com.ruoyi.domain.vo.SearchHistoryResponse;

@Mapper
public interface RecommendationBehaviorMapper extends BaseMapper<RecommendationBehavior>
{
    List<RecommendationBehavior> selectRecentByUser(@Param("userId") Long userId,
            @Param("beginTime") LocalDateTime beginTime);

    int deleteBefore(@Param("expireTime") LocalDateTime expireTime);

    List<SearchHistoryResponse> selectSearchHistory(@Param("userId") Long userId, @Param("limit") int limit);

    int deleteSearchHistory(Long userId);

    List<HotSearchResponse> selectHotSearches(@Param("beginTime") LocalDateTime beginTime,
            @Param("minDistinctUsers") int minDistinctUsers);
}
