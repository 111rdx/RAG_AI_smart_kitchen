package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class MemberIdsRequest
{
    @NotEmpty(message = "成员不能为空")
    private List<@Positive(message = "成员ID不合法") Long> memberIds;
}
