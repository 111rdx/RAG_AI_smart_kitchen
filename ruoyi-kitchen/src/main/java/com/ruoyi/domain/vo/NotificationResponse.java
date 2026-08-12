package com.ruoyi.domain.vo;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.Setter;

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
