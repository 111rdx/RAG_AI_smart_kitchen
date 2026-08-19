package com.ruoyi.user_controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.service.IBannerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户端首页轮播图接口。 */
@Tag(name = "用户端轮播图")
@RestController
@RequestMapping("/kitchen/banners")
@RequiredArgsConstructor
public class BannerController extends BaseController
{
    private final IBannerService bannerService;

    @Operation(summary = "查询当前有效轮播图")
    @GetMapping
    public AjaxResult list()
    {
        return success(bannerService.listVisible());
    }
}
