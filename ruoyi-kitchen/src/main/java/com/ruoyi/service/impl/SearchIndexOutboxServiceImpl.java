package com.ruoyi.service.impl;

import com.ruoyi.enums.search.SearchAggregateType;
import com.ruoyi.mapper.SearchIndexOutboxMapper;
import com.ruoyi.service.ISearchIndexOutboxService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SearchIndexOutboxServiceImpl implements ISearchIndexOutboxService
{
    private final SearchIndexOutboxMapper outboxMapper;

    @Override
    public void enqueue(SearchAggregateType aggregateType, Long aggregateId)
    {
        if (aggregateType != null && aggregateId != null)
        {
            outboxMapper.upsert(aggregateType.name(), aggregateId);
        }
    }
}
