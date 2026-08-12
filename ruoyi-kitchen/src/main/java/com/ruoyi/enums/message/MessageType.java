package com.ruoyi.enums.message;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum MessageType implements CodeValue
{
    TEXT("0"),
    IMAGE("1"),
    RECIPE_CARD("2"),
    ANNOUNCEMENT("3"),
    SYSTEM("4"),
    FEED_CARD("5");

    private final String value;

    MessageType(String value)
    {
        this.value = value;
    }
}
