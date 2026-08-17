package com.ruoyi.user_controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.ContentReportHandleRequest;
import com.ruoyi.service.IContentReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 管理端社区举报处理接口。 */
@Tag(name = "管理端社区举报")
@RestController
@RequestMapping("/kitchen/admin/reports")
@Validated
@RequiredArgsConstructor
public class ContentReportAdminController extends BaseController
{
    private final IContentReportService reportService;

    @Operation(summary = "查询举报列表")
    @PreAuthorize("@ss.hasPermi('kitchen:report:list')")
    @GetMapping
    public TableDataInfo list(@RequestParam(required = false) String status)
    {
        startPage();
        return getDataTable(reportService.listAdmin(status));
    }

    @Operation(summary = "查询举报详情")
    @PreAuthorize("@ss.hasPermi('kitchen:report:query')")
    @GetMapping("/{reportId}")
    public AjaxResult detail(@Parameter(required = true) @PathVariable @Positive Long reportId)
    {
        return success(reportService.getAdmin(reportId));
    }

    @Operation(summary = "处理举报")
    @PreAuthorize("@ss.hasPermi('kitchen:report:handle')")
    @PostMapping("/{reportId}/handle")
    @Log(title = "社区举报处理", businessType = BusinessType.UPDATE)
    public AjaxResult handle(@Parameter(required = true) @PathVariable @Positive Long reportId,
            @Valid @RequestBody ContentReportHandleRequest request)
    {
        reportService.handle(getUserId(), reportId, request);
        return success();
    }
}
