package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** 后台处理社区举报请求。 */
@Getter
@Setter
public class ContentReportHandleRequest
{
    @NotBlank(message = "处理动作不能为空")
    @Pattern(regexp = "IGNORE|HIDE", message = "处理动作不合法")
    private String action;

    @Size(max = 500, message = "处理说明不能超过500个字符")
    private String remark;
}
