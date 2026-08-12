package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 举报处理状态。 */
@Getter
public enum ReportStatus implements CodeValue
{
    PENDING("0"),
    PROCESSED("1"),
    REJECTED("2");

    private final String value;

    ReportStatus(String value)
    {
        this.value = value;
    }
}
