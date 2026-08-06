package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum FeedVisibility implements CodeValue
{
    PUBLIC("0"),
    PRIVATE("1");

    private final String value;

    FeedVisibility(String value)
    {
        this.value = value;
    }
}
