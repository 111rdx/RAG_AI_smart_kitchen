package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 举报对象类型。 */
@Getter
public enum ReportTargetType implements CodeValue
{
    RECIPE("0"),
    FEED("1"),
    COMMENT("2"),
    USER("3");

    private final String value;

    ReportTargetType(String value)
    {
        this.value = value;
    }
}
