package com.ruoyi.domain.dto;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RecipeStepRequest
{
    @Size(max = 2000, message = "步骤内容不能超过2000个字符")
    private String content;

    @Size(max = 500, message = "步骤图片地址不能超过500个字符")
    private String imageUrl;
}
