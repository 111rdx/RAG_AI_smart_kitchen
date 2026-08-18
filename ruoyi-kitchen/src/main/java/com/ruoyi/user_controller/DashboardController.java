package com.ruoyi.user_controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.service.IDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 管理端仪表盘接口。 */
@Tag(name = "管理端仪表盘")
@RestController
@RequestMapping("/kitchen/admin/dashboard")
@RequiredArgsConstructor
public class DashboardController extends BaseController
{
    private final IDashboardService dashboardService;

    @Operation(summary = "查询仪表盘聚合数据")
    @PreAuthorize("@ss.hasPermi('kitchen:dashboard:view')")
    @GetMapping
    public AjaxResult dashboard()
    {
        return success(dashboardService.getDashboard());
    }
}
