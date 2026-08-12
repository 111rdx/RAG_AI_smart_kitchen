package com.ruoyi.controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.service.INotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户端系统通知")
@RestController
@RequestMapping("/kitchen/notifications")
@Validated
@RequiredArgsConstructor
public class NotificationController extends BaseController
{
    private final INotificationService notificationService;

    @Operation(summary = "查询系统通知")
    @GetMapping
    public AjaxResult list()
    {
        return success(notificationService.list(getUserId()));
    }

    @Operation(summary = "查询消息与通知未读汇总")
    @GetMapping("/unread-summary")
    public AjaxResult unreadSummary()
    {
        return success(notificationService.unreadSummary(getUserId()));
    }

    @Operation(summary = "标记单条通知已读")
    @PutMapping("/{notificationId}/read")
    public AjaxResult markRead(@Parameter(required = true) @PathVariable @Positive Long notificationId)
    {
        notificationService.markRead(getUserId(), notificationId);
        return success();
    }

    @Operation(summary = "标记全部通知已读")
    @PutMapping("/read-all")
    public AjaxResult markAllRead()
    {
        notificationService.markAllRead(getUserId());
        return success();
    }
}
