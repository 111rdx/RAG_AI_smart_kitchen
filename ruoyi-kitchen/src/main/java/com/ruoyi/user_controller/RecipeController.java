package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.RecipeCommentRequest;
import com.ruoyi.domain.dto.RecipeQuery;
import com.ruoyi.domain.dto.RecipeSaveRequest;
import com.ruoyi.domain.vo.RecipeSearchPage;
import com.ruoyi.common.core.page.PageDomain;
import com.ruoyi.common.core.page.TableSupport;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.service.IRecipeCommentService;
import com.ruoyi.service.IRecipeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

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
    private final IRecipeCommentService recipeCommentService;

    /** 查询已公开菜谱。 */
    @Operation(summary = "查询公开菜谱列表")
    @GetMapping
    public TableDataInfo list(@Valid RecipeQuery query)
    {
        if (StringUtils.isNotBlank(query.getKeyword()))
        {
            PageDomain page = TableSupport.getPageDomain();
            RecipeSearchPage result = recipeService.searchPublic(AppSecurityUtils.getAppUserId(), query, page.getPageNum(), page.getPageSize());
            return getDataTable(result.getRows(), result.getTotal());
        }
        startPage();
        return getDataTable(recipeService.listPublic(AppSecurityUtils.getAppUserId(), query));
    }

    /** 查询公开菜谱详情。 */
    @Operation(summary = "查询公开菜谱详情")
    @GetMapping("/{recipeId}")
    public AjaxResult detail(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        return success(recipeService.getPublic(AppSecurityUtils.getAppUserId(), recipeId));
    }

    /** 获取客户端分享所需的标准化元数据。 */
    @Operation(summary = "查询菜谱分享信息")
    @GetMapping("/{recipeId}/share")
    public AjaxResult shareInfo(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        return success(recipeService.getShareInfo(recipeId));
    }

    /** 查询我的收藏。 */
    @Operation(summary = "查询我的收藏菜谱")
    @GetMapping("/favorites")
    public TableDataInfo favorites(@Valid RecipeQuery query)
    {
        startPage();
        return getDataTable(recipeService.listFavorites(AppSecurityUtils.getAppUserId(), query));
    }

    /** 点赞菜谱。 */
    @Operation(summary = "点赞菜谱")
    @PostMapping("/{recipeId}/likes")
    @Log(title = "菜谱点赞", businessType = BusinessType.UPDATE)
    public AjaxResult like(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.like(recipeId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 取消点赞菜谱。 */
    @Operation(summary = "取消点赞菜谱")
    @DeleteMapping("/{recipeId}/likes")
    @Log(title = "菜谱点赞", businessType = BusinessType.UPDATE)
    public AjaxResult unlike(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.unlike(recipeId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 收藏菜谱。 */
    @Operation(summary = "收藏菜谱")
    @PostMapping("/{recipeId}/favorites")
    @Log(title = "菜谱收藏", businessType = BusinessType.INSERT)
    public AjaxResult favorite(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.favorite(recipeId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 取消收藏菜谱。 */
    @Operation(summary = "取消收藏菜谱")
    @DeleteMapping("/{recipeId}/favorites")
    @Log(title = "菜谱收藏", businessType = BusinessType.DELETE)
    public AjaxResult unfavorite(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.unfavorite(recipeId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 查询菜谱评论。 */
    @Operation(summary = "查询菜谱评论")
    @GetMapping("/{recipeId}/comments")
    public TableDataInfo comments(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        startPage();
        return getDataTable(recipeCommentService.listComments(recipeId, AppSecurityUtils.getAppUserId()));
    }

    /** 发布菜谱评论或回复。 */
    @Operation(summary = "发布菜谱评论或回复")
    @PostMapping("/{recipeId}/comments")
    @Log(title = "菜谱评论", businessType = BusinessType.INSERT)
    public AjaxResult createComment(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Valid @RequestBody RecipeCommentRequest request)
    {
        AjaxResult result = success();
        result.put("commentId", recipeCommentService.createComment(recipeId, AppSecurityUtils.getAppUserId(), request));
        return result;
    }

    /** 删除我的菜谱评论。 */
    @Operation(summary = "删除我的菜谱评论")
    @DeleteMapping("/{recipeId}/comments/{commentId}")
    @Log(title = "菜谱评论", businessType = BusinessType.DELETE)
    public AjaxResult deleteComment(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Parameter(description = "评论ID", required = true) @PathVariable @Positive Long commentId)
    {
        recipeCommentService.deleteComment(recipeId, commentId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 点赞评论。 */
    @Operation(summary = "点赞菜谱评论")
    @PostMapping("/{recipeId}/comments/{commentId}/likes")
    @Log(title = "菜谱评论点赞", businessType = BusinessType.UPDATE)
    public AjaxResult likeComment(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Parameter(description = "评论ID", required = true) @PathVariable @Positive Long commentId)
    {
        recipeCommentService.likeComment(recipeId, commentId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 取消点赞评论。 */
    @Operation(summary = "取消点赞菜谱评论")
    @DeleteMapping("/{recipeId}/comments/{commentId}/likes")
    @Log(title = "菜谱评论点赞", businessType = BusinessType.UPDATE)
    public AjaxResult unlikeComment(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Parameter(description = "评论ID", required = true) @PathVariable @Positive Long commentId)
    {
        recipeCommentService.unlikeComment(recipeId, commentId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 查询当前用户的菜谱。 */
    @Operation(summary = "查询我的菜谱列表")
    @GetMapping("/me")
    public TableDataInfo mine(@Valid RecipeQuery query)
    {
        startPage();
        return getDataTable(recipeService.listMine(AppSecurityUtils.getAppUserId(), query));
    }

    /** 查询当前用户的菜谱详情。 */
    @Operation(summary = "查询我的菜谱详情")
    @GetMapping("/me/{recipeId}")
    public AjaxResult myDetail(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        return success(recipeService.getMine(recipeId, AppSecurityUtils.getAppUserId()));
    }

    /** 保存菜谱草稿。 */
    @Operation(summary = "新建菜谱草稿")
    @PostMapping("/drafts")
    @Log(title = "菜谱草稿", businessType = BusinessType.INSERT)
    public AjaxResult createDraft(@Valid @RequestBody RecipeSaveRequest request)
    {
        AjaxResult result = success();
        result.put("recipeId", recipeService.createDraft(AppSecurityUtils.getAppUserId(), request));
        return result;
    }

    /** 更新菜谱草稿。 */
    @Operation(summary = "更新菜谱草稿")
    @PutMapping("/{recipeId}/draft")
    @Log(title = "菜谱草稿", businessType = BusinessType.UPDATE)
    public AjaxResult updateDraft(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId,
            @Valid @RequestBody RecipeSaveRequest request)
    {
        recipeService.updateDraft(recipeId, AppSecurityUtils.getAppUserId(), request);
        return success();
    }

    /** 将草稿提交至后台审核。 */
    @Operation(summary = "提交菜谱审核")
    @PostMapping("/{recipeId}/submit")
    @Log(title = "菜谱提交审核", businessType = BusinessType.UPDATE)
    public AjaxResult submit(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.submit(recipeId, AppSecurityUtils.getAppUserId());
        return success();
    }

    /** 删除当前用户的菜谱。 */
    @Operation(summary = "删除我的菜谱")
    @DeleteMapping("/{recipeId}")
    @Log(title = "我的菜谱", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(description = "菜谱ID", required = true) @PathVariable @Positive Long recipeId)
    {
        recipeService.deleteMine(recipeId, AppSecurityUtils.getAppUserId());
        return success();
    }
}
