package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.service.IFeedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户关注关系接口。 */
@Tag(name = "用户端社区关注")
@RestController
@RequestMapping("/kitchen/users")
@Validated
@RequiredArgsConstructor
public class CommunityFollowController extends BaseController
{
    private final IFeedService feedService;

    @Operation(summary = "关注用户")
    @PostMapping("/{userId}/follow")
    @Log(title = "社区关注", businessType = BusinessType.INSERT)
    public AjaxResult follow(@Parameter(required = true) @PathVariable @Positive Long userId)
    {
        feedService.follow(getUserId(), userId);
        return success();
    }

    @Operation(summary = "取消关注用户")
    @DeleteMapping("/{userId}/follow")
    @Log(title = "社区关注", businessType = BusinessType.DELETE)
    public AjaxResult unfollow(@Parameter(required = true) @PathVariable @Positive Long userId)
    {
        feedService.unfollow(getUserId(), userId);
        return success();
    }
}
