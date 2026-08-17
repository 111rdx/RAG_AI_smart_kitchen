package com.ruoyi.enums.recommendation;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 推荐算法使用的用户行为来源。 */
@Getter
public enum BehaviorSource implements CodeValue
{
    HOME("0"),
    SEARCH("1"),
    COMMUNITY("2"),
    BANNER("3");

    private final String value;

    BehaviorSource(String value)
    {
        this.value = value;
    }
}
