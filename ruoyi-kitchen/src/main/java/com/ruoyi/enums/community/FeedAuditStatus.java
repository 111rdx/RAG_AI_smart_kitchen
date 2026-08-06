package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum FeedAuditStatus implements CodeValue
{
    PENDING("0"),
    APPROVED("1"),
    REJECTED("2");

    private final String value;

    FeedAuditStatus(String value)
    {
        this.value = value;
    }
}
