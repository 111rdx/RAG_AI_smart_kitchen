package com.ruoyi.domain.vo;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UnreadSummaryResponse
{
    private Long conversationUnreadCount;
    private Long notificationUnreadCount;
    private Long totalUnreadCount;
}
