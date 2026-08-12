package com.ruoyi.domain.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeIngredientRequest
{
    @Size(max = 100, message = "食材名称不能超过100个字符")
    private String name;

    @Size(max = 100, message = "食材用量不能超过100个字符")
    private String amount;
}
