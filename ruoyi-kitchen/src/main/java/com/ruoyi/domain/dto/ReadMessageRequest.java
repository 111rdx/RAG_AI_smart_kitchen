package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReadMessageRequest
{
    @NotNull(message = "最后已读消息不能为空")
    @Positive(message = "最后已读消息不合法")
    private Long lastReadMessageId;
}
