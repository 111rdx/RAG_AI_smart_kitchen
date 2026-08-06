package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.service.IRecipeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

/**
 * 用户端菜谱接口。
 */
@Tag(name = "用户端菜谱")
@RestController
@RequestMapping("/kitchen/recipes")
@Validated
@RequiredArgsConstructor
public class RecipeController extends BaseController
{
    private final IRecipeService recipeService;

    /** 查询已公开菜谱。 */
    @Operation(summary = "查询公开菜谱列表")
    @GetMapping
    public TableDataInfo list(@Valid RecipeQuery query)
    {
        startPage();
        return getDataTable(recipeService.listPublic(query));
    }

    /** 查询公开菜谱详情。 */
    @Operation(summary = "查询公开菜谱详情")
    @GetMapping("/{recipeId}")
    public AjaxResult detail(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        return success(recipeService.getPublic(recipeId));
    }

    /** 查询当前用户的菜谱。 */
    @Operation(summary = "查询我的菜谱列表")
    @GetMapping("/me")
    public TableDataInfo mine(@Valid RecipeQuery query)
    {
        startPage();
        return getDataTable(recipeService.listMine(getUserId(), query));
    }

    /** 查询当前用户的菜谱详情。 */
    @Operation(summary = "查询我的菜谱详情")
    @GetMapping("/me/{recipeId}")
    public AjaxResult myDetail(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        return success(recipeService.getMine(recipeId, getUserId()));
    }

    /** 保存菜谱草稿。 */
    @Operation(summary = "新建菜谱草稿")
    @PostMapping("/drafts")
    @Log(title = "菜谱草稿", businessType = BusinessType.INSERT)
    public AjaxResult createDraft(@Valid @RequestBody RecipeSaveRequest request)
    {
        AjaxResult result = success();
        result.put("recipeId", recipeService.createDraft(getUserId(), request));
        return result;
    }

    /** 更新菜谱草稿。 */
    @Operation(summary = "更新菜谱草稿")
    @PutMapping("/{recipeId}/draft")
    @Log(title = "菜谱草稿", businessType = BusinessType.UPDATE)
    public AjaxResult updateDraft(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Valid @RequestBody RecipeSaveRequest request)
    {
        recipeService.updateDraft(recipeId, getUserId(), request);
        return success();
    }

    /** 将草稿提交至后台审核。 */
    @Operation(summary = "提交菜谱审核")
    @PostMapping("/{recipeId}/submit")
    @Log(title = "菜谱提交审核", businessType = BusinessType.UPDATE)
    public AjaxResult submit(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.submit(recipeId, getUserId());
        return success();
    }

    /** 删除当前用户的菜谱。 */
    @Operation(summary = "删除我的菜谱")
    @DeleteMapping("/{recipeId}")
    @Log(title = "我的菜谱", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.deleteMine(recipeId, getUserId());
        return success();
    }
}
