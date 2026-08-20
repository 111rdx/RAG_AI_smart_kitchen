package com.ruoyi.service.impl;

import com.github.pagehelper.PageHelper;
import com.ruoyi.domain.vo.HotSearchResponse;
import com.ruoyi.domain.vo.SearchHistoryResponse;
import com.ruoyi.domain.vo.SearchIndexStatusResponse;
import com.ruoyi.mapper.RecommendationBehaviorMapper;
import com.ruoyi.service.IRecipeSearchEngine;
import com.ruoyi.service.ISearchSupportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SearchSupportServiceImpl implements ISearchSupportService
{
    private static final int HOT_DAYS = 7;
    private static final int MIN_DISTINCT_USERS = 2;

    private final RecommendationBehaviorMapper behaviorMapper;
    private final IRecipeSearchEngine searchEngine;

    @Override
    public List<SearchHistoryResponse> history(Long userId, int limit)
    {
        return behaviorMapper.selectSearchHistory(userId, Math.min(limit, 20));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void clearHistory(Long userId)
    {
        behaviorMapper.deleteSearchHistory(userId);
    }

    @Override
    public List<HotSearchResponse> hotSearches(int pageNum, int pageSize)
    {
        PageHelper.startPage(pageNum, pageSize);
        List<HotSearchResponse> rows = behaviorMapper.selectHotSearches(LocalDateTime.now().minusDays(HOT_DAYS),
                MIN_DISTINCT_USERS);
        int offset = (pageNum - 1) * pageSize;
        LocalDateTime newThreshold = LocalDateTime.now().minusHours(24);
        for (int index = 0; index < rows.size(); index++)
        {
            HotSearchResponse row = rows.get(index);
            int rank = offset + index + 1;
            row.setRank(rank);
            if (rank == 1)
            {
                row.setTrend("BURST");
            }
            else if (rank == 2)
            {
                row.setTrend("HOT");
            }
            else if (row.getFirstSearchTime() != null && row.getFirstSearchTime().isAfter(newThreshold))
            {
                row.setTrend("NEW");
            }
            else
            {
                row.setTrend("NONE");
            }
        }
        return rows;
    }

    @Override
    public SearchIndexStatusResponse indexStatus()
    {
        return searchEngine.status();
    }

    @Override
    public long rebuildIndex()
    {
        return searchEngine.rebuild();
    }
}
