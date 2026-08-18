package com.ruoyi.service.impl;

import com.ruoyi.domain.vo.DashboardHotRecipe;
import com.ruoyi.domain.vo.DashboardResponse;
import com.ruoyi.domain.vo.DashboardTrendItem;
import com.ruoyi.mapper.DashboardMapper;
import com.ruoyi.service.IDashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 管理端仪表盘聚合服务。 */
@Service
public class DashboardServiceImpl implements IDashboardService
{
    static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final int TREND_DAYS = 7;
    private static final int HOT_RECIPE_LIMIT = 5;
    private static final String[] WEEKDAY_NAMES = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private final DashboardMapper dashboardMapper;
    private final Clock clock;

    @Autowired
    public DashboardServiceImpl(DashboardMapper dashboardMapper)
    {
        this(dashboardMapper, Clock.system(BUSINESS_ZONE));
    }

    DashboardServiceImpl(DashboardMapper dashboardMapper, Clock clock)
    {
        this.dashboardMapper = dashboardMapper;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    @Override
    public DashboardResponse getDashboard()
    {
        LocalDate today = LocalDate.now(clock);
        LocalDate firstDay = today.minusDays(TREND_DAYS - 1L);
        LocalDateTime dayBegin = today.atStartOfDay();
        LocalDateTime dayEnd = today.plusDays(1).atStartOfDay();

        DashboardResponse response = new DashboardResponse();
        response.setSummary(dashboardMapper.selectSummary(dayBegin, dayEnd));
        response.setSevenDayTrend(fillTrend(firstDay, dashboardMapper.selectTrend(firstDay.atStartOfDay(), dayEnd)));
        response.setUserStatusDistribution(dashboardMapper.selectUserStatusDistribution());
        response.setPendingItems(dashboardMapper.selectPendingItems());
        List<DashboardHotRecipe> hotRecipes = dashboardMapper.selectHotRecipes(HOT_RECIPE_LIMIT);
        response.setHotRecipes(hotRecipes == null ? Collections.emptyList() : hotRecipes);
        return response;
    }

    private List<DashboardTrendItem> fillTrend(LocalDate firstDay, List<DashboardTrendItem> records)
    {
        Map<LocalDate, DashboardTrendItem> recordByDate = new HashMap<>();
        if (records != null)
        {
            for (DashboardTrendItem record : records)
            {
                recordByDate.put(record.getDate(), record);
            }
        }

        List<DashboardTrendItem> result = new ArrayList<>(TREND_DAYS);
        for (int i = 0; i < TREND_DAYS; i++)
        {
            LocalDate date = firstDay.plusDays(i);
            DashboardTrendItem item = recordByDate.getOrDefault(date, emptyTrend(date));
            item.setDate(date);
            item.setWeekday(WEEKDAY_NAMES[date.getDayOfWeek().getValue() - 1]);
            item.setConversationCount(defaultZero(item.getConversationCount()));
            item.setRecognitionCount(defaultZero(item.getRecognitionCount()));
            result.add(item);
        }
        return result;
    }

    private DashboardTrendItem emptyTrend(LocalDate date)
    {
        DashboardTrendItem item = new DashboardTrendItem();
        item.setDate(date);
        item.setConversationCount(0L);
        item.setRecognitionCount(0L);
        return item;
    }

    private long defaultZero(Long value)
    {
        return value == null ? 0L : value;
    }
}
