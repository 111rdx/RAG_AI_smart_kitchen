package com.ruoyi.enums.recommendation;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 推荐算法使用的用户行为类型。 */
@Getter
public enum BehaviorType implements CodeValue
{
    EXPOSURE("0"),
    CLICK("1"),
    VIEW("2"),
    LIKE("3"),
    FAVORITE("4"),
    SEARCH("5");

    private final String value;

    BehaviorType(String value)
    {
        this.value = value;
    }
}
