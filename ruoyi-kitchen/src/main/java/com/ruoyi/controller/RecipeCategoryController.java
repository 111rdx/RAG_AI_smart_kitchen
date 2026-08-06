package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.RecipeCategoryRequest;
import com.ruoyi.service.IRecipeCategoryService;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 菜谱分类查询与后台维护接口。
 */
@Tag(name = "菜谱分类")
@RestController
@Validated
@RequiredArgsConstructor
public class RecipeCategoryController extends BaseController
{
    private final IRecipeCategoryService categoryService;

    /** 查询用户端可用分类。 */
    @Operation(summary = "查询启用的菜谱分类")
    @GetMapping("/kitchen/categories")
    public AjaxResult enabledList()
    {
        return success(categoryService.listEnabled());
    }

    /** 查询后台分类列表。 */
    @Operation(summary = "查询后台菜谱分类列表")
    @PreAuthorize("@ss.hasPermi('kitchen:category:list')")
    @GetMapping("/kitchen/admin/categories")
    public AjaxResult adminList()
    {
        return success(categoryService.listAdmin());
    }

    /** 查询后台分类详情。 */
    @Operation(summary = "查询后台菜谱分类详情")
    @PreAuthorize("@ss.hasPermi('kitchen:category:query')")
    @GetMapping("/kitchen/admin/categories/{categoryId}")
    public AjaxResult detail(@Parameter(description = "分类ID", required = true) @PathVariable @Positive Long categoryId)
    {
        return success(categoryService.getAdmin(categoryId));
    }

    /** 新增菜谱分类。 */
    @Operation(summary = "新增菜谱分类")
    @PreAuthorize("@ss.hasPermi('kitchen:category:add')")
    @PostMapping("/kitchen/admin/categories")
    @Log(title = "菜谱分类", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody RecipeCategoryRequest request)
    {
        AjaxResult result = success();
        result.put("categoryId", categoryService.create(request));
        return result;
    }

    /** 编辑菜谱分类。 */
    @Operation(summary = "编辑菜谱分类")
    @PreAuthorize("@ss.hasPermi('kitchen:category:edit')")
    @PutMapping("/kitchen/admin/categories/{categoryId}")
    @Log(title = "菜谱分类", businessType = BusinessType.UPDATE)
    public AjaxResult update(@Parameter(description = "分类ID", required = true) @PathVariable @Positive Long categoryId,
            @Valid @RequestBody RecipeCategoryRequest request)
    {
        categoryService.update(categoryId, request);
        return success();
    }

    /** 删除菜谱分类。 */
    @Operation(summary = "删除菜谱分类")
    @PreAuthorize("@ss.hasPermi('kitchen:category:remove')")
    @DeleteMapping("/kitchen/admin/categories/{categoryId}")
    @Log(title = "菜谱分类", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(description = "分类ID", required = true) @PathVariable @Positive Long categoryId)
    {
        categoryService.delete(categoryId);
        return success();
    }
}
