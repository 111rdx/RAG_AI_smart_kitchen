package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

/** 仪表盘待办数量。 */
@Getter
@Setter
public class DashboardPendingItems
{
    private Long recipeReviewCount;
    private Long feedReviewCount;
    private Long reportCount;
    private Long feedbackCount;
}
