package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** 管理端仪表盘聚合响应。 */
@Getter
@Setter
public class DashboardResponse
{
    private DashboardSummary summary;
    private List<DashboardTrendItem> sevenDayTrend;
    private DashboardUserStatusDistribution userStatusDistribution;
    private DashboardPendingItems pendingItems;
    private List<DashboardHotRecipe> hotRecipes;
}
