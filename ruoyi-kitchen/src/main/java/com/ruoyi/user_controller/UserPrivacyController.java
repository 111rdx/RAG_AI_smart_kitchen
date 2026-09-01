package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.service.IUserPrivacyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Tag(name = "用户端隐私设置")
@RestController
@RequestMapping("/kitchen/blacklist")
@Validated
@RequiredArgsConstructor
public class UserPrivacyController extends BaseController
{
    private final IUserPrivacyService privacyService;

    @Operation(summary = "查询黑名单")
    @GetMapping
    public AjaxResult list()
    {
        return success(privacyService.listBlockedUsers(AppSecurityUtils.getAppUserId()));
    }

    @Operation(summary = "加入黑名单")
    @PostMapping("/{userId}")
    public AjaxResult block(@Parameter(required = true) @PathVariable @Positive Long userId)
    {
        privacyService.block(AppSecurityUtils.getAppUserId(), userId);
        return success();
    }

    @Operation(summary = "移出黑名单")
    @DeleteMapping("/{userId}")
    public AjaxResult unblock(@Parameter(required = true) @PathVariable @Positive Long userId)
    {
        privacyService.unblock(AppSecurityUtils.getAppUserId(), userId);
        return success();
    }
}
