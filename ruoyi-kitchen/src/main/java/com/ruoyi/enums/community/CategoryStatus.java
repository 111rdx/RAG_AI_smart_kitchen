package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum CategoryStatus implements CodeValue
{
    ENABLED("0"),
    DISABLED("1");

    private final String value;

    CategoryStatus(String value)
    {
        this.value = value;
    }

}
