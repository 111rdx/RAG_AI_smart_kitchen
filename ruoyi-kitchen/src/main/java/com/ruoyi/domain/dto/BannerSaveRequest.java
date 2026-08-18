package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** 新增或编辑轮播图请求。 */
@Getter
@Setter
public class BannerSaveRequest
{
    @NotBlank(message = "轮播图标题不能为空")
    @Size(max = 100, message = "轮播图标题不能超过100个字符")
    private String title;

    @Size(max = 200, message = "轮播图副标题不能超过200个字符")
    private String subtitle;

    @NotBlank(message = "轮播图片不能为空")
    @Size(max = 500, message = "轮播图片地址不能超过500个字符")
    private String imageUrl;

    @NotBlank(message = "跳转类型不能为空")
    @Pattern(regexp = "[0-3]", message = "跳转类型不合法")
    private String linkType;

    @NotBlank(message = "跳转目标不能为空")
    @Size(max = 500, message = "跳转目标不能超过500个字符")
    private String linkTarget;

    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    @NotNull(message = "结束时间不能为空")
    private LocalDateTime endTime;

    @NotNull(message = "排序位置不能为空")
    @Positive(message = "排序位置必须大于0")
    private Integer sortNo;

    @NotBlank(message = "轮播图状态不能为空")
    @Pattern(regexp = "[01]", message = "轮播图状态只能为0或1")
    private String status;
}
