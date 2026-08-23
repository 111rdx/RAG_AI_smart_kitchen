package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.domain.vo.HotSearchResponse;
import com.ruoyi.service.ISearchSupportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "用户端搜索")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/kitchen/search")
public class SearchController extends BaseController
{
    private final ISearchSupportService searchService;

    @Operation(summary = "查询我的搜索历史")
    @GetMapping("/history")
    public AjaxResult history(@RequestParam(defaultValue = "10") @Min(1) @Max(20) int limit)
    {
        return success(searchService.history(AppSecurityUtils.getAppUserId(), limit));
    }

    @Operation(summary = "清空我的搜索历史")
    @DeleteMapping("/history")
    public AjaxResult clearHistory()
    {
        searchService.clearHistory(AppSecurityUtils.getAppUserId());
        return success();
    }

    @Operation(summary = "查询热门搜索词")
    @GetMapping("/hot")
    public TableDataInfo<List<HotSearchResponse>> hot(
            @RequestParam(defaultValue = "1") @Min(1) int pageNum,
            @RequestParam(defaultValue = "8") @Min(1) @Max(20) int pageSize)
    {
        List<HotSearchResponse> rows = searchService.hotSearches(pageNum, pageSize);
        return getDataTable(rows);
    }
}
