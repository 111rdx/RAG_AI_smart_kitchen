package com.ruoyi.mapper;

import com.ruoyi.domain.vo.DashboardHotRecipe;
import com.ruoyi.domain.vo.DashboardPendingItems;
import com.ruoyi.domain.vo.DashboardSummary;
import com.ruoyi.domain.vo.DashboardTrendItem;
import com.ruoyi.domain.vo.DashboardUserStatusDistribution;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface DashboardMapper
{
    DashboardSummary selectSummary(@Param("dayBegin") LocalDateTime dayBegin,
            @Param("dayEnd") LocalDateTime dayEnd);

    List<DashboardTrendItem> selectTrend(@Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    DashboardUserStatusDistribution selectUserStatusDistribution();

    DashboardPendingItems selectPendingItems();

    List<DashboardHotRecipe> selectHotRecipes(@Param("limit") int limit);
}
