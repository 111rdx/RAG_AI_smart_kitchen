package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.AnnouncementRequest;
import com.ruoyi.domain.dto.CreateGroupRequest;
import com.ruoyi.domain.dto.MemberIdsRequest;
import com.ruoyi.service.IMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

@Tag(name = "用户端群组管理")
@RestController
@RequestMapping("/kitchen/groups")
@Validated
@RequiredArgsConstructor
public class GroupController extends BaseController
{
    private final IMessageService messageService;

    @Operation(summary = "创建群聊")
    @PostMapping
    @Log(title = "创建群聊", businessType = BusinessType.INSERT)
    public AjaxResult create(@Valid @RequestBody CreateGroupRequest request)
    {
        AjaxResult result = success();
        result.put("conversationId", messageService.createGroup(getUserId(), request));
        return result;
    }

    @Operation(summary = "查询群成员")
    @GetMapping("/{conversationId}/members")
    public AjaxResult members(@Parameter(required = true) @PathVariable @Positive Long conversationId)
    {
        return success(messageService.listMembers(getUserId(), conversationId));
    }

    @Operation(summary = "邀请群成员")
    @PostMapping("/{conversationId}/members")
    @Log(title = "邀请群成员", businessType = BusinessType.INSERT)
    public AjaxResult addMembers(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Valid @RequestBody MemberIdsRequest request)
    {
        messageService.addMembers(getUserId(), conversationId, request.getMemberIds());
        return success();
    }

    @Operation(summary = "移除群成员")
    @DeleteMapping("/{conversationId}/members/{memberId}")
    @Log(title = "移除群成员", businessType = BusinessType.DELETE)
    public AjaxResult removeMember(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Parameter(required = true) @PathVariable @Positive Long memberId)
    {
        messageService.removeMember(getUserId(), conversationId, memberId);
        return success();
    }

    @Operation(summary = "退出群聊")
    @PostMapping("/{conversationId}/leave")
    public AjaxResult leave(@Parameter(required = true) @PathVariable @Positive Long conversationId)
    {
        messageService.leave(getUserId(), conversationId);
        return success();
    }

    @Operation(summary = "设置或取消管理员")
    @PutMapping("/{conversationId}/members/{memberId}/administrator")
    public AjaxResult changeAdministrator(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Parameter(required = true) @PathVariable @Positive Long memberId, @RequestParam boolean enabled)
    {
        messageService.changeAdministrator(getUserId(), conversationId, memberId, enabled);
        return success();
    }

    @Operation(summary = "查询群公告")
    @GetMapping("/{conversationId}/announcements")
    public AjaxResult announcements(@Parameter(required = true) @PathVariable @Positive Long conversationId)
    {
        return success(messageService.listAnnouncements(getUserId(), conversationId));
    }

    @Operation(summary = "发布群公告")
    @PostMapping("/{conversationId}/announcements")
    @Log(title = "发布群公告", businessType = BusinessType.INSERT)
    public AjaxResult createAnnouncement(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Valid @RequestBody AnnouncementRequest request)
    {
        AjaxResult result = success();
        result.put("announcementId", messageService.createAnnouncement(getUserId(), conversationId, request));
        return result;
    }

    @Operation(summary = "修改群公告")
    @PutMapping("/{conversationId}/announcements/{announcementId}")
    public AjaxResult updateAnnouncement(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Parameter(required = true) @PathVariable @Positive Long announcementId, @Valid @RequestBody AnnouncementRequest request)
    {
        messageService.updateAnnouncement(getUserId(), conversationId, announcementId, request);
        return success();
    }

    @Operation(summary = "删除群公告")
    @DeleteMapping("/{conversationId}/announcements/{announcementId}")
    public AjaxResult deleteAnnouncement(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Parameter(required = true) @PathVariable @Positive Long announcementId)
    {
        messageService.deleteAnnouncement(getUserId(), conversationId, announcementId);
        return success();
    }

    @Operation(summary = "标记群公告已读")
    @PutMapping("/{conversationId}/announcements/{announcementId}/read")
    public AjaxResult markAnnouncementRead(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Parameter(required = true) @PathVariable @Positive Long announcementId)
    {
        messageService.markAnnouncementRead(getUserId(), conversationId, announcementId);
        return success();
    }

    @Operation(summary = "解散我的群聊")
    @DeleteMapping("/{conversationId}")
    @Log(title = "解散群聊", businessType = BusinessType.DELETE)
    public AjaxResult disband(@Parameter(required = true) @PathVariable @Positive Long conversationId)
    {
        messageService.disbandByOwner(getUserId(), conversationId);
        return success();
    }
}
