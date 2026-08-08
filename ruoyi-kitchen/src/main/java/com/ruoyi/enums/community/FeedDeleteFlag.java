package com.ruoyi.enums.community;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 动态逻辑删除状态。 */
@Getter
public enum FeedDeleteFlag implements CodeValue
{
    NORMAL("0"),
    DELETED("2");

    private final String value;

    FeedDeleteFlag(String value)
    {
        this.value = value;
    }
}
