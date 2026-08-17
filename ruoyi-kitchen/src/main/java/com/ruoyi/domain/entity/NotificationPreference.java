package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("ms_notification_preference")
public class NotificationPreference
{
    @TableId("user_id")
    private Long userId;
    private String pushEnabled;
    private String messageEnabled;
    private String likeEnabled;
    private String commentEnabled;
}
