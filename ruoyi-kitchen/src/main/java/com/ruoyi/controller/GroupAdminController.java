package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.service.IMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理端群组管理")
@RestController
@RequestMapping("/kitchen/admin/groups")
@Validated
@RequiredArgsConstructor
public class GroupAdminController extends BaseController
{
    private final IMessageService messageService;

    @Operation(summary = "查询群组管理列表")
    @PreAuthorize("@ss.hasPermi('kitchen:group:list')")
    @GetMapping
    public TableDataInfo list(@RequestParam(required = false) String keyword)
    {
        startPage();
        return getDataTable(messageService.listAdminGroups(keyword));
    }

    @Operation(summary = "查询群组管理详情")
    @PreAuthorize("@ss.hasPermi('kitchen:group:list')")
    @GetMapping("/{conversationId}")
    public AjaxResult detail(@Parameter(required = true) @PathVariable @Positive Long conversationId)
    {
        return success(messageService.getAdminGroup(conversationId));
    }

    @Operation(summary = "解散违规群组")
    @PreAuthorize("@ss.hasPermi('kitchen:group:remove')")
    @DeleteMapping("/{conversationId}")
    @Log(title = "后台解散群组", businessType = BusinessType.DELETE)
    public AjaxResult disband(@Parameter(required = true) @PathVariable @Positive Long conversationId)
    {
        messageService.disband(getUserId(), conversationId);
        return success();
    }
}
