package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum ContentTargetType implements CodeValue
{
    RECIPE("0"),
    FEED("1"),
    COMMENT("2");

    private final String value;

    ContentTargetType(String value)
    {
        this.value = value;
    }
}
