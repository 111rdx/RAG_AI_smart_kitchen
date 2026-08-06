package com.ruoyi.enums.message;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum ConversationStatus implements CodeValue
{
    NORMAL("0"),
    DISBANDED("1");

    private final String value;

    ConversationStatus(String value)
    {
        this.value = value;
    }
}
