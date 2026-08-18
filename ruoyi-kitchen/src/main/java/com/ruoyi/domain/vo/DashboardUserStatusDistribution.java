package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

/** 仪表盘用户社区状态分布。 */
@Getter
@Setter
public class DashboardUserStatusDistribution
{
    private Long normalCount;
    private Long mutedCount;
    private Long bannedCount;
}
