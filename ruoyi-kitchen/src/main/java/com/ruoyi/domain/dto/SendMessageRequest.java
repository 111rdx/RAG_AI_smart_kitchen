package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SendMessageRequest
{
    @NotBlank(message = "消息类型不能为空")
    private String messageType;
    @Size(max = 2000, message = "消息内容不能超过2000个字符")
    private String content;
    @Positive(message = "卡片目标不合法")
    private Long targetId;
    @NotNull(message = "客户端消息ID不能为空")
    @Size(max = 64, message = "客户端消息ID不能超过64个字符")
    private String clientMessageId;
}
