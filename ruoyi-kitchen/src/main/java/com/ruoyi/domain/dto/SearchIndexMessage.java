package com.ruoyi.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SearchIndexMessage
{
    public static final int CURRENT_SCHEMA_VERSION = 1;

    private String messageId;
    private String aggregateType;
    private Long aggregateId;
    private Long eventVersion;
    private LocalDateTime occurredAt;
    private Integer schemaVersion;
}
