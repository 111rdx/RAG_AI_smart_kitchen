package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum ContentActionType implements CodeValue
{
    LIKE("0"),
    FAVORITE("1");

    private final String value;

    ContentActionType(String value)
    {
        this.value = value;
    }
}
