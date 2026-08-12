package com.ruoyi.enums.message;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum ConversationType implements CodeValue
{
    PRIVATE("0"),
    GROUP("1"),
    SYSTEM("2");

    private final String value;

    ConversationType(String value)
    {
        this.value = value;
    }
}
