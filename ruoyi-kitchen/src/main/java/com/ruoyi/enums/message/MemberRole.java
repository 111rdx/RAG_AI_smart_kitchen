package com.ruoyi.enums.message;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum MemberRole implements CodeValue
{
    OWNER("0"),
    ADMIN("1"),
    MEMBER("2");

    private final String value;

    MemberRole(String value)
    {
        this.value = value;
    }
}
