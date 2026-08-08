package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.dto.RecipeRejectRequest;
import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.service.IRecipeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端菜谱管理与审核接口。
 */
@Tag(name = "管理端菜谱")
@RestController
@RequestMapping("/kitchen/admin/recipes")
@Validated
@RequiredArgsConstructor
public class RecipeAdminController extends BaseController
{
    private final IRecipeService recipeService;

    /** 查询后台菜谱列表。 */
    @Operation(summary = "查询后台菜谱列表")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:list')")
    @GetMapping
    public TableDataInfo list(@Valid RecipeQuery query)
    {
        startPage();
        return getDataTable(recipeService.listAdmin(query));
    }

    /** 查询后台菜谱详情。 */
    @Operation(summary = "查询后台菜谱详情")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:query')")
    @GetMapping("/{recipeId}")
    public AjaxResult detail(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        return success(recipeService.getAdmin(recipeId));
    }

    /** 新增后台菜谱。 */
    @Operation(summary = "新增后台菜谱")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:add')")
    @PostMapping
    @Log(title = "后台菜谱", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody RecipeSaveRequest request)
    {
        AjaxResult result = success();
        result.put("recipeId", recipeService.createAdmin(getUserId(), request));
        return result;
    }

    /** 编辑后台菜谱。 */
    @Operation(summary = "编辑后台菜谱")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:edit')")
    @PutMapping("/{recipeId}")
    @Log(title = "后台菜谱", businessType = BusinessType.UPDATE)
    public AjaxResult update(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Valid @RequestBody RecipeSaveRequest request)
    {
        recipeService.updateAdmin(recipeId, request);
        return success();
    }

    /** 修改已审核菜谱的上下架状态。 */
    @Operation(summary = "修改菜谱上下架状态")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:edit')")
    @PutMapping("/{recipeId}/publish-status")
    @Log(title = "菜谱上下架", businessType = BusinessType.UPDATE)
    public AjaxResult changePublishStatus(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Parameter(description = "上架状态：0下架，1上架", required = true) @RequestParam @NotBlank String publishStatus)
    {
        recipeService.changePublishStatus(recipeId, publishStatus);
        return success();
    }

    /** 删除后台菜谱。 */
    @Operation(summary = "删除后台菜谱")
    @PreAuthorize("@ss.hasPermi('kitchen:recipe:remove')")
    @DeleteMapping("/{recipeId}")
    @Log(title = "后台菜谱", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.deleteAdmin(recipeId);
        return success();
    }

    /** 查询审核列表。 */
    @Operation(summary = "查询菜谱审核列表")
    @PreAuthorize("@ss.hasPermi('kitchen:review:list')")
    @GetMapping("/reviews")
    public TableDataInfo reviews(@Valid RecipeQuery query)
    {
        startPage();
        return getDataTable(recipeService.listReview(query));
    }

    /** 查询审核统计。 */
    @Operation(summary = "查询菜谱审核统计")
    @PreAuthorize("@ss.hasPermi('kitchen:review:list')")
    @GetMapping("/review-summary")
    public AjaxResult reviewSummary()
    {
        return success(recipeService.getReviewSummary());
    }

    /** 通过菜谱审核。 */
    @Operation(summary = "通过菜谱审核")
    @PreAuthorize("@ss.hasPermi('kitchen:review:approve')")
    @PostMapping("/{recipeId}/approve")
    @Log(title = "菜谱审核", businessType = BusinessType.UPDATE)
    public AjaxResult approve(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.approve(recipeId, getUserId());
        return success();
    }

    /** 驳回菜谱审核。 */
    @Operation(summary = "驳回菜谱审核")
    @PreAuthorize("@ss.hasPermi('kitchen:review:reject')")
    @PostMapping("/{recipeId}/reject")
    @Log(title = "菜谱审核", businessType = BusinessType.UPDATE)
    public AjaxResult reject(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Valid @RequestBody RecipeRejectRequest request)
    {
        recipeService.reject(recipeId, getUserId(), request.getReason());
        return success();
    }
}
