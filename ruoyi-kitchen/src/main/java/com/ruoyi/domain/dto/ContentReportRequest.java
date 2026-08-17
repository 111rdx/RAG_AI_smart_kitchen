package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 提交社区举报请求。 */
@Getter
@Setter
public class ContentReportRequest
{
    @NotBlank(message = "举报对象类型不能为空")
    @Pattern(regexp = "[0123]", message = "举报对象类型不合法")
    private String targetType;

    @NotNull(message = "举报对象不能为空")
    @Positive(message = "举报对象ID必须为正整数")
    private Long targetId;

    @NotBlank(message = "举报原因不能为空")
    @Size(max = 100, message = "举报原因不能超过100个字符")
    private String reason;

    @Size(max = 500, message = "举报说明不能超过500个字符")
    private String description;
}
