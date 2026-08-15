package com.ruoyi.user_controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.FeedRejectRequest;
import com.ruoyi.enums.community.FeedAuditStatus;
import com.ruoyi.service.IFeedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 管理端社区动态审核接口。 */
@Tag(name = "管理端社区动态")
@RestController
@RequestMapping("/kitchen/admin/feeds")
@Validated
@RequiredArgsConstructor
public class FeedAdminController extends BaseController
{
    private final IFeedService feedService;

    @Operation(summary = "查询动态管理列表")
    @PreAuthorize("@ss.hasPermi('kitchen:feed:list')")
    @GetMapping
    public TableDataInfo list(@Valid FeedQuery query)
    {
        startPage();
        return getDataTable(feedService.listAdmin(query));
    }

    @Operation(summary = "查询动态审核列表")
    @PreAuthorize("@ss.hasPermi('kitchen:feed:list')")
    @GetMapping("/reviews")
    public TableDataInfo reviews(@Valid FeedQuery query)
    {
        startPage();
        query.setAuditStatus(FeedAuditStatus.PENDING.getValue());
        return getDataTable(feedService.listAdmin(query));
    }

    @Operation(summary = "查询动态管理详情")
    @PreAuthorize("@ss.hasPermi('kitchen:feed:query')")
    @GetMapping("/{feedId}")
    public AjaxResult detail(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        return success(feedService.getAdmin(feedId));
    }

    @Operation(summary = "通过动态审核")
    @PreAuthorize("@ss.hasPermi('kitchen:feed:approve')")
    @PostMapping("/{feedId}/approve")
    @Log(title = "动态审核", businessType = BusinessType.UPDATE)
    public AjaxResult approve(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.approve(getUserId(), feedId);
        return success();
    }

    @Operation(summary = "驳回动态审核")
    @PreAuthorize("@ss.hasPermi('kitchen:feed:reject')")
    @PostMapping("/{feedId}/reject")
    @Log(title = "动态审核", businessType = BusinessType.UPDATE)
    public AjaxResult reject(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Valid @RequestBody FeedRejectRequest request)
    {
        feedService.reject(getUserId(), feedId, request.getReason());
        return success();
    }

    @Operation(summary = "恢复已驳回动态", description = "恢复为待审核状态并清除原驳回原因。")
    @PreAuthorize("@ss.hasPermi('kitchen:feed:restore')")
    @PostMapping("/{feedId}/restore")
    @Log(title = "动态审核恢复", businessType = BusinessType.UPDATE)
    public AjaxResult restore(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.restore(getUserId(), feedId);
        return success();
    }
}
