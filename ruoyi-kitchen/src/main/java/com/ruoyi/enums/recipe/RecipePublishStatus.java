package com.ruoyi.enums.recipe;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum RecipePublishStatus implements CodeValue
{
    OFF("0"),
    ON("1");

    private final String value;

    RecipePublishStatus(String value)
    {
        this.value = value;
    }

}
