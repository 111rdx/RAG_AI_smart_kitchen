package com.ruoyi.service;

import com.ruoyi.domain.vo.HotSearchResponse;
import com.ruoyi.domain.vo.SearchHistoryResponse;
import com.ruoyi.domain.vo.SearchIndexStatusResponse;

import java.util.List;

public interface ISearchSupportService
{
    List<SearchHistoryResponse> history(Long userId, int limit);

    void clearHistory(Long userId);

    List<HotSearchResponse> hotSearches(int pageNum, int pageSize);

    SearchIndexStatusResponse indexStatus();

    long rebuildIndex();
}
