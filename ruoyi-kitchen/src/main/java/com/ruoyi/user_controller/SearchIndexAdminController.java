package com.ruoyi.user_controller;

import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.service.ISearchSupportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "搜索索引管理")
@RestController
@RequiredArgsConstructor
@RequestMapping("/kitchen/admin/search-index")
public class SearchIndexAdminController extends BaseController
{
    private final ISearchSupportService searchService;

    @Operation(summary = "查询搜索索引状态")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:edit')")
    @GetMapping("/status")
    public AjaxResult status()
    {
        return success(searchService.indexStatus());
    }

    @Operation(summary = "重建菜谱搜索索引")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:edit')")
    @PostMapping("/rebuild")
    public AjaxResult rebuild()
    {
        AjaxResult result = success();
        result.put("documentCount", searchService.rebuildIndex());
        return result;
    }
}
