package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.FeedCommentRequest;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.FeedSaveRequest;
import com.ruoyi.domain.vo.RecommendationPage;
import com.ruoyi.domain.vo.RecommendationTableDataInfo;
import com.ruoyi.domain.vo.FeedResponse;
import com.ruoyi.service.IFeedCommentService;
import com.ruoyi.service.IFeedService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** 用户端社区动态接口。 */
@Tag(name = "用户端社区动态")
@RestController
@RequestMapping("/kitchen/feeds")
@Validated
@RequiredArgsConstructor
public class FeedController extends BaseController
{
    private final IFeedService feedService;
    private final IFeedCommentService feedCommentService;

    @Operation(summary = "查询社区动态", description = "type 为 recommend 或 following；recommend 首次请求不传推荐批次参数，换一批时回传响应中的recommendationRequestId与nextCursor；following按发布时间倒序返回。")
    @GetMapping
    public TableDataInfo list(@RequestParam(defaultValue = "recommend") String type, @Valid FeedQuery query,
            @RequestParam(required = false) String recommendationRequestId,
            @RequestParam(required = false) @Min(value = 0, message = "推荐游标不能小于0") Integer cursor)
    {
        if ("recommend".equals(type))
        {
            com.ruoyi.common.core.page.PageDomain pageDomain = com.ruoyi.common.core.page.TableSupport.getPageDomain();
            RecommendationPage<FeedResponse> page = feedService.listRecommended(AppSecurityUtils.getAppUserId(), query,
                    pageDomain.getPageNum(), pageDomain.getPageSize(), recommendationRequestId, cursor);
            return new RecommendationTableDataInfo<>(page);
        }
        if ("following".equals(type))
        {
            startPage();
            return getDataTable(feedService.listFollowing(AppSecurityUtils.getAppUserId(), query));
        }
        throw new ServiceException("动态流类型不合法");
    }

    @Operation(summary = "查询热门话题")
    @GetMapping("/topics/hot")
    public AjaxResult hotTopics(@RequestParam(defaultValue = "10") @Min(1) @Max(20) int limit)
    {
        return success(feedService.listHotTopics(limit));
    }

    @Operation(summary = "查询动态详情")
    @GetMapping("/{feedId}")
    public AjaxResult detail(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        return success(feedService.getPublic(AppSecurityUtils.getAppUserId(), feedId));
    }

    @Operation(summary = "查询我的动态")
    @GetMapping("/me")
    public TableDataInfo mine(@Valid FeedQuery query)
    {
        startPage();
        return getDataTable(feedService.listMine(AppSecurityUtils.getAppUserId(), query));
    }

    @Operation(summary = "查询我的动态详情")
    @GetMapping("/me/{feedId}")
    public AjaxResult myDetail(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        return success(feedService.getMine(AppSecurityUtils.getAppUserId(), feedId));
    }

    @Operation(summary = "查询我收藏的动态")
    @GetMapping("/favorites")
    public TableDataInfo favorites(@Valid FeedQuery query)
    {
        startPage();
        return getDataTable(feedService.listFavorites(AppSecurityUtils.getAppUserId(), query));
    }

    @Operation(summary = "查询我点赞的动态")
    @GetMapping("/likes")
    public TableDataInfo likes(@Valid FeedQuery query)
    {
        startPage();
        return getDataTable(feedService.listLikes(AppSecurityUtils.getAppUserId(), query));
    }

    @Operation(summary = "发布动态", description = "动态发布后进入管理端审核，审核通过后才会出现在公开社区。")
    @PostMapping
    @Log(title = "社区动态", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody FeedSaveRequest request)
    {
        AjaxResult result = success();
        result.put("feedId", feedService.create(AppSecurityUtils.getAppUserId(), request));
        return result;
    }

    @Operation(summary = "修改被驳回动态并重新提交审核")
    @PutMapping("/{feedId}/resubmit")
    @Log(title = "社区动态重新提交", businessType = BusinessType.UPDATE)
    public AjaxResult resubmit(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Valid @RequestBody FeedSaveRequest request)
    {
        feedService.resubmit(AppSecurityUtils.getAppUserId(), feedId, request);
        return success();
    }

    @Operation(summary = "删除我的动态")
    @DeleteMapping("/{feedId}")
    @Log(title = "社区动态", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.deleteMine(AppSecurityUtils.getAppUserId(), feedId);
        return success();
    }

    @Operation(summary = "点赞动态")
    @PostMapping("/{feedId}/likes")
    @Log(title = "动态点赞", businessType = BusinessType.UPDATE)
    public AjaxResult like(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.like(AppSecurityUtils.getAppUserId(), feedId);
        return success();
    }

    @Operation(summary = "取消点赞动态")
    @DeleteMapping("/{feedId}/likes")
    @Log(title = "动态点赞", businessType = BusinessType.UPDATE)
    public AjaxResult unlike(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.unlike(AppSecurityUtils.getAppUserId(), feedId);
        return success();
    }

    @Operation(summary = "收藏动态")
    @PostMapping("/{feedId}/favorites")
    @Log(title = "动态收藏", businessType = BusinessType.INSERT)
    public AjaxResult favorite(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.favorite(AppSecurityUtils.getAppUserId(), feedId);
        return success();
    }

    @Operation(summary = "取消收藏动态")
    @DeleteMapping("/{feedId}/favorites")
    @Log(title = "动态收藏", businessType = BusinessType.DELETE)
    public AjaxResult unfavorite(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.unfavorite(AppSecurityUtils.getAppUserId(), feedId);
        return success();
    }

    @Operation(summary = "查询动态评论")
    @GetMapping("/{feedId}/comments")
    public TableDataInfo comments(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        startPage();
        return getDataTable(feedCommentService.listComments(feedId, AppSecurityUtils.getAppUserId()));
    }

    @Operation(summary = "发布动态评论或回复")
    @PostMapping("/{feedId}/comments")
    @Log(title = "动态评论", businessType = BusinessType.INSERT)
    public AjaxResult createComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Valid @RequestBody FeedCommentRequest request)
    {
        AjaxResult result = success();
        result.put("commentId", feedCommentService.createComment(feedId, AppSecurityUtils.getAppUserId(), request));
        return result;
    }

    @Operation(summary = "删除我的动态评论")
    @DeleteMapping("/{feedId}/comments/{commentId}")
    @Log(title = "动态评论", businessType = BusinessType.DELETE)
    public AjaxResult deleteComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Parameter(required = true) @PathVariable @Positive Long commentId)
    {
        feedCommentService.deleteComment(feedId, commentId, AppSecurityUtils.getAppUserId());
        return success();
    }

    @Operation(summary = "点赞动态评论")
    @PostMapping("/{feedId}/comments/{commentId}/likes")
    @Log(title = "动态评论点赞", businessType = BusinessType.UPDATE)
    public AjaxResult likeComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Parameter(required = true) @PathVariable @Positive Long commentId)
    {
        feedCommentService.likeComment(feedId, commentId, AppSecurityUtils.getAppUserId());
        return success();
    }

    @Operation(summary = "取消点赞动态评论")
    @DeleteMapping("/{feedId}/comments/{commentId}/likes")
    @Log(title = "动态评论点赞", businessType = BusinessType.UPDATE)
    public AjaxResult unlikeComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Parameter(required = true) @PathVariable @Positive Long commentId)
    {
        feedCommentService.unlikeComment(feedId, commentId, AppSecurityUtils.getAppUserId());
        return success();
    }
}
