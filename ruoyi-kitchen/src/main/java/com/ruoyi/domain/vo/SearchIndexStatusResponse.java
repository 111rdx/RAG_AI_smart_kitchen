package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SearchIndexStatusResponse
{
    private boolean enabled;
    private boolean available;
    private String indexAlias;
    private long documentCount;
    private long outboxPending;
    private Integer queueMessages;
    private Integer deadLetterMessages;
    private String lastError;
}
