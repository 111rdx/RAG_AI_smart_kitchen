package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/** 仪表盘单日对话与识图趋势。 */
@Getter
@Setter
public class DashboardTrendItem
{
    private LocalDate date;
    private String weekday;
    private Long conversationCount;
    private Long recognitionCount;
}
