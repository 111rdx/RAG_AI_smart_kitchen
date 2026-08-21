package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.ContentReportRequest;
import com.ruoyi.service.IContentReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户端社区举报接口。 */
@Tag(name = "用户端社区举报")
@RestController
@RequestMapping("/kitchen/reports")
@RequiredArgsConstructor
public class ContentReportController extends BaseController
{
    private final IContentReportService reportService;

    @Operation(summary = "提交举报")
    @PostMapping
    @Log(title = "社区举报", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody ContentReportRequest request)
    {
        AjaxResult result = success();
        result.put("reportId", reportService.create(AppSecurityUtils.getAppUserId(), request));
        return result;
    }

    @Operation(summary = "查询我的举报")
    @GetMapping
    public TableDataInfo mine()
    {
        startPage();
        return getDataTable(reportService.listMine(AppSecurityUtils.getAppUserId()));
    }
}
