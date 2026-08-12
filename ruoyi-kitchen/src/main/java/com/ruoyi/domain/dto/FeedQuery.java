package com.ruoyi.domain.dto;

import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** 动态列表查询条件。 */
@Getter
@Setter
public class FeedQuery
{
    private String keyword;
    private String topic;
    @Pattern(regexp = "[012]", message = "审核状态不合法")
    private String auditStatus;

    @Pattern(regexp = "[01]", message = "可见范围不合法")
    private String visibility;
}
