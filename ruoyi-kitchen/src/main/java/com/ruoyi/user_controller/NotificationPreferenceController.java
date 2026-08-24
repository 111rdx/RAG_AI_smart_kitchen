package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.domain.dto.NotificationPreferenceRequest;
import com.ruoyi.service.INotificationPreferenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "用户端通知设置")
@RestController
@RequestMapping("/kitchen/notification-preferences")
@RequiredArgsConstructor
public class NotificationPreferenceController extends BaseController
{
    private final INotificationPreferenceService preferenceService;

    @Operation(summary = "查询通知设置")
    @GetMapping
    public AjaxResult get()
    {
        return success(preferenceService.get(AppSecurityUtils.getAppUserId()));
    }

    @Operation(summary = "更新通知设置")
    @PutMapping
    public AjaxResult update(@Valid @RequestBody NotificationPreferenceRequest request)
    {
        preferenceService.update(AppSecurityUtils.getAppUserId(), request);
        return success();
    }
}
