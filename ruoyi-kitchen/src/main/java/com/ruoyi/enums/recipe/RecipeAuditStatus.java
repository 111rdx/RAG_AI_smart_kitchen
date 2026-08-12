package com.ruoyi.enums.recipe;

import com.ruoyi.enums.common.CodeValue;
import lombok.Getter;

@Getter
public enum RecipeAuditStatus implements CodeValue
{
    DRAFT("0"),
    PENDING("1"),
    APPROVED("2"),
    REJECTED("3");

    private final String value;

    RecipeAuditStatus(String value)
    {
        this.value = value;
    }

}
