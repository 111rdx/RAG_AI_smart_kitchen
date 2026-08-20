package com.ruoyi.service;

import com.ruoyi.enums.search.SearchAggregateType;

public interface ISearchIndexOutboxService
{
    void enqueue(SearchAggregateType aggregateType, Long aggregateId);
}
