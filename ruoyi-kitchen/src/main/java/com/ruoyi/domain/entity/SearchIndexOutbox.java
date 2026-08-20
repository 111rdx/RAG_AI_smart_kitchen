package com.ruoyi.domain.entity;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class SearchIndexOutbox
{
    private String aggregateType;
    private Long aggregateId;
    private Long eventVersion;
    private Integer attemptCount;
    private LocalDateTime nextRetryTime;
    private String lastError;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
