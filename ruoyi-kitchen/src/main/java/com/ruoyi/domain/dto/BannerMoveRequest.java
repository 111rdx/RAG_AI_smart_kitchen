package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** 轮播图位置移动请求。 */
@Getter
@Setter
public class BannerMoveRequest
{
    @NotBlank(message = "移动方向不能为空")
    @Pattern(regexp = "UP|DOWN", message = "移动方向只能为UP或DOWN")
    private String direction;
}
