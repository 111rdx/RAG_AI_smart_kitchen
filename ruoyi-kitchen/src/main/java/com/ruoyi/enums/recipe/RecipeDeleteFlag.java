package com.ruoyi.enums.recipe;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

/** 菜谱删除标志的数据库取值。 */
@Getter
public enum RecipeDeleteFlag implements CodeValue
{
    NORMAL("0"),
    DELETED("2");

    private final String value;

    RecipeDeleteFlag(String value)
    {
        this.value = value;
    }

}
