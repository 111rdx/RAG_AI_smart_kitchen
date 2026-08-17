package com.ruoyi.enums.message;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 消息状态。 */
@Getter
public enum MessageStatus implements CodeValue
{
    NORMAL("0"),
    RECALLED("1");

    private final String value;

    MessageStatus(String value)
    {
        this.value = value;
    }
}
