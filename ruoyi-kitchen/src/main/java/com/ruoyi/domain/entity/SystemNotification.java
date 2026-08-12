package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@TableName("ms_system_notification")
public class SystemNotification
{
    @TableId(value = "notification_id", type = IdType.AUTO)
    private Long notificationId;
    private Long userId;
    private String notificationType;
    private String title;
    private String content;
    private String targetType;
    private Long targetId;
    private String readFlag;
    private LocalDateTime createTime;
}
