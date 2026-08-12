package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CreatePrivateConversationRequest
{
    @NotNull(message = "接收用户不能为空")
    @Positive(message = "接收用户不合法")
    private Long recipientId;
}
