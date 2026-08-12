package com.ruoyi.controller;

import com.ruoyi.common.annotation.Log;
import com.ruoyi.common.core.controller.BaseController;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.enums.BusinessType;
import com.ruoyi.domain.dto.CreatePrivateConversationRequest;
import com.ruoyi.domain.dto.ReadMessageRequest;
import com.ruoyi.domain.dto.SendMessageRequest;
import com.ruoyi.service.IMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户端通讯会话")
@RestController
@RequestMapping("/kitchen/conversations")
@Validated
@RequiredArgsConstructor
public class ConversationController extends BaseController
{
    private final IMessageService messageService;

    @Operation(summary = "查询私信和群聊会话", description = "type 可传 0（私信）或 1（群聊），keyword 同时检索名称与消息文本。")
    @GetMapping
    public AjaxResult list(@RequestParam(required = false) String type, @RequestParam(required = false) String keyword)
    {
        return success(messageService.listConversations(getUserId(), type, keyword));
    }

    @Operation(summary = "发起或获取私信会话")
    @PostMapping("/private")
    public AjaxResult createPrivate(@Valid @RequestBody CreatePrivateConversationRequest request)
    {
        AjaxResult result = success();
        result.put("conversationId", messageService.createPrivate(getUserId(), request.getRecipientId()));
        return result;
    }

    @Operation(summary = "查询聊天消息", description = "beforeId 为空时返回最新50条；传入时返回该消息之前的50条。")
    @GetMapping("/{conversationId}/messages")
    public AjaxResult messages(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @RequestParam(required = false) @Positive Long beforeId)
    {
        return success(messageService.listMessages(getUserId(), conversationId, beforeId));
    }

    @Operation(summary = "发送消息", description = "支持文字、图片、菜谱卡片与动态卡片；clientMessageId 用于重试幂等。")
    @PostMapping("/{conversationId}/messages")
    @Log(title = "发送聊天消息", businessType = BusinessType.INSERT)
    public AjaxResult send(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Valid @RequestBody SendMessageRequest request)
    {
        return success(messageService.send(getUserId(), conversationId, request));
    }

    @Operation(summary = "标记会话已读")
    @PutMapping("/{conversationId}/read")
    public AjaxResult markRead(@Parameter(required = true) @PathVariable @Positive Long conversationId,
            @Valid @RequestBody ReadMessageRequest request)
    {
        messageService.markRead(getUserId(), conversationId, request.getLastReadMessageId());
        return success();
    }
}
