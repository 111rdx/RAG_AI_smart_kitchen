package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** 轮播图上下架请求。 */
@Getter
@Setter
public class BannerStatusRequest
{
    @NotBlank(message = "轮播图状态不能为空")
    @Pattern(regexp = "[01]", message = "轮播图状态只能为0或1")
    private String status;
}
