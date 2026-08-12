package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class NotificationResponse
{
    private Long notificationId;
    private String notificationType;
    private String title;
    private String content;
    private String targetType;
    private Long targetId;
    private String readFlag;
    private LocalDateTime createTime;
}
