package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.dto.FeedCommentRequest;
import com.ruoyi.domain.dto.FeedQuery;
import com.ruoyi.domain.dto.FeedSaveRequest;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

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

    @Operation(summary = "查询社区动态", description = "type 为 recommend 或 following；推荐按审核通过时间倒序返回。")
    @GetMapping
    public TableDataInfo list(@RequestParam(defaultValue = "recommend") String type, @Valid FeedQuery query)
    {
        startPage();
        if ("recommend".equals(type))
        {
            return getDataTable(feedService.listPublic(getUserId(), query));
        }
        if ("following".equals(type))
        {
            return getDataTable(feedService.listFollowing(getUserId(), query));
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
        return success(feedService.getPublic(getUserId(), feedId));
    }

    @Operation(summary = "查询我的动态")
    @GetMapping("/me")
    public TableDataInfo mine(@Valid FeedQuery query)
    {
        startPage();
        return getDataTable(feedService.listMine(getUserId(), query));
    }

    @Operation(summary = "查询我的动态详情")
    @GetMapping("/me/{feedId}")
    public AjaxResult myDetail(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        return success(feedService.getMine(getUserId(), feedId));
    }

    @Operation(summary = "查询我收藏的动态")
    @GetMapping("/favorites")
    public TableDataInfo favorites(@Valid FeedQuery query)
    {
        startPage();
        return getDataTable(feedService.listFavorites(getUserId(), query));
    }

    @Operation(summary = "发布动态", description = "动态发布后进入管理端审核，审核通过后才会出现在公开社区。")
    @PostMapping
    @Log(title = "社区动态", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody FeedSaveRequest request)
    {
        AjaxResult result = success();
        result.put("feedId", feedService.create(getUserId(), request));
        return result;
    }

    @Operation(summary = "修改被驳回动态并重新提交审核")
    @PutMapping("/{feedId}/resubmit")
    @Log(title = "社区动态重新提交", businessType = BusinessType.UPDATE)
    public AjaxResult resubmit(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Valid @RequestBody FeedSaveRequest request)
    {
        feedService.resubmit(getUserId(), feedId, request);
        return success();
    }

    @Operation(summary = "删除我的动态")
    @DeleteMapping("/{feedId}")
    @Log(title = "社区动态", businessType = BusinessType.DELETE)
    public AjaxResult delete(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.deleteMine(getUserId(), feedId);
        return success();
    }

    @Operation(summary = "点赞动态")
    @PostMapping("/{feedId}/likes")
    @Log(title = "动态点赞", businessType = BusinessType.UPDATE)
    public AjaxResult like(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.like(getUserId(), feedId);
        return success();
    }

    @Operation(summary = "取消点赞动态")
    @DeleteMapping("/{feedId}/likes")
    @Log(title = "动态点赞", businessType = BusinessType.UPDATE)
    public AjaxResult unlike(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.unlike(getUserId(), feedId);
        return success();
    }

    @Operation(summary = "收藏动态")
    @PostMapping("/{feedId}/favorites")
    @Log(title = "动态收藏", businessType = BusinessType.INSERT)
    public AjaxResult favorite(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.favorite(getUserId(), feedId);
        return success();
    }

    @Operation(summary = "取消收藏动态")
    @DeleteMapping("/{feedId}/favorites")
    @Log(title = "动态收藏", businessType = BusinessType.DELETE)
    public AjaxResult unfavorite(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        feedService.unfavorite(getUserId(), feedId);
        return success();
    }

    @Operation(summary = "查询动态评论")
    @GetMapping("/{feedId}/comments")
    public TableDataInfo comments(@Parameter(required = true) @PathVariable @Positive Long feedId)
    {
        startPage();
        return getDataTable(feedCommentService.listComments(feedId, getUserId()));
    }

    @Operation(summary = "发布动态评论或回复")
    @PostMapping("/{feedId}/comments")
    @Log(title = "动态评论", businessType = BusinessType.INSERT)
    public AjaxResult createComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Valid @RequestBody FeedCommentRequest request)
    {
        AjaxResult result = success();
        result.put("commentId", feedCommentService.createComment(feedId, getUserId(), request));
        return result;
    }

    @Operation(summary = "删除我的动态评论")
    @DeleteMapping("/{feedId}/comments/{commentId}")
    @Log(title = "动态评论", businessType = BusinessType.DELETE)
    public AjaxResult deleteComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Parameter(required = true) @PathVariable @Positive Long commentId)
    {
        feedCommentService.deleteComment(feedId, commentId, getUserId());
        return success();
    }

    @Operation(summary = "点赞动态评论")
    @PostMapping("/{feedId}/comments/{commentId}/likes")
    @Log(title = "动态评论点赞", businessType = BusinessType.UPDATE)
    public AjaxResult likeComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Parameter(required = true) @PathVariable @Positive Long commentId)
    {
        feedCommentService.likeComment(feedId, commentId, getUserId());
        return success();
    }

    @Operation(summary = "取消点赞动态评论")
    @DeleteMapping("/{feedId}/comments/{commentId}/likes")
    @Log(title = "动态评论点赞", businessType = BusinessType.UPDATE)
    public AjaxResult unlikeComment(@Parameter(required = true) @PathVariable @Positive Long feedId,
            @Parameter(required = true) @PathVariable @Positive Long commentId)
    {
        feedCommentService.unlikeComment(feedId, commentId, getUserId());
        return success();
    }
}
