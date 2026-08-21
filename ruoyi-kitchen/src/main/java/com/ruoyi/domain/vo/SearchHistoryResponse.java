package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class SearchHistoryResponse
{
    private String keyword;
    private LocalDateTime searchedTime;
}
