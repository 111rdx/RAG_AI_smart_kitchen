package com.ruoyi.enums.notification;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 用户通知开关：0 开启，1 关闭。 */
@Getter
public enum NotificationSwitch implements CodeValue
{
    ENABLED("0"),
    DISABLED("1");

    private final String value;

    NotificationSwitch(String value)
    {
        this.value = value;
    }

    public boolean isEnabled()
    {
        return this == ENABLED;
    }
}
