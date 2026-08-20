package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class HotSearchResponse
{
    private Integer rank;
    private String keyword;
    private Long searchCount;
    private String trend;
    private LocalDateTime firstSearchTime;
}
