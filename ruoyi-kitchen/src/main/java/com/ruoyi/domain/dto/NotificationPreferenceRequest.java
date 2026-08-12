package com.ruoyi.domain.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class NotificationPreferenceRequest
{
    @NotNull(message = "推送通知设置不能为空")
    private Boolean pushEnabled;
    @NotNull(message = "消息提醒设置不能为空")
    private Boolean messageEnabled;
    @NotNull(message = "点赞提醒设置不能为空")
    private Boolean likeEnabled;
    @NotNull(message = "评论提醒设置不能为空")
    private Boolean commentEnabled;
}
