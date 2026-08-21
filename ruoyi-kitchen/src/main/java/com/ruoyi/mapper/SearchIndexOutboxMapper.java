package com.ruoyi.mapper;

import com.ruoyi.domain.entity.SearchIndexOutbox;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SearchIndexOutboxMapper
{
    int upsert(@Param("aggregateType") String aggregateType, @Param("aggregateId") Long aggregateId);

    List<SearchIndexOutbox> selectReady(@Param("now") LocalDateTime now, @Param("limit") int limit);

    int deleteConfirmed(@Param("aggregateType") String aggregateType, @Param("aggregateId") Long aggregateId,
            @Param("eventVersion") Long eventVersion);

    int markFailure(@Param("aggregateType") String aggregateType, @Param("aggregateId") Long aggregateId,
            @Param("eventVersion") Long eventVersion, @Param("nextRetryTime") LocalDateTime nextRetryTime,
            @Param("lastError") String lastError);

    long countPending();
}
