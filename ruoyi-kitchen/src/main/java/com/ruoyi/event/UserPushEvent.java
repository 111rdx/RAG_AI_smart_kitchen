package com.ruoyi.event;

public record UserPushEvent(Long userId, String destination, Object payload)
{
}
