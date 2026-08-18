package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

/** 仪表盘顶部汇总指标。 */
@Getter
@Setter
public class DashboardSummary
{
    private Long cumulativeUserCount;
    private Long recipeCount;
    private Long todayConversationCount;
    private Long todayRecognitionCount;
}
