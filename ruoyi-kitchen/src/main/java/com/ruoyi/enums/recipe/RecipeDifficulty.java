package com.ruoyi.enums.recipe;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum RecipeDifficulty implements CodeValue
{
    EASY("0"),
    MEDIUM("1"),
    HARD("2");

    private final String value;

    RecipeDifficulty(String value)
    {
        this.value = value;
    }

}
