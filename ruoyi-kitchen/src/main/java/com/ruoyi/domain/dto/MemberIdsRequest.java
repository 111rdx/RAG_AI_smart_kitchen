package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MemberIdsRequest
{
    @NotEmpty(message = "成员不能为空")
    private List<@Positive(message = "成员ID不合法") Long> memberIds;
}
