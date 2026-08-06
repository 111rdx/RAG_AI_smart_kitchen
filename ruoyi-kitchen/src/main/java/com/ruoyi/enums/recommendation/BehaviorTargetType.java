package com.ruoyi.enums.recommendation;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 推荐算法记录的行为目标类型。 */
@Getter
public enum BehaviorTargetType implements CodeValue
{
    RECIPE("0"),
    FEED("1"),
    BANNER("2"),
    CATEGORY("3");

    private final String value;

    BehaviorTargetType(String value)
    {
        this.value = value;
    }
}
