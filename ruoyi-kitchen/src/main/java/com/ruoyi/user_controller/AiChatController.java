package com.ruoyi.user_controller;

import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.domain.entity.AiChatLog;
import com.ruoyi.service.IAiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.Map;

@RestController
@RequestMapping("/aiChat")
@Tag(name = "AI交流")
public class AiChatController {

    @Resource
    private IAiChatService aiChatService;

    @Operation(summary = "AI流式对话")
    @Anonymous
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@RequestParam(value = "message", defaultValue = "你好") String message) {
        Long userId = null;
        try {
            SysUser user = SecurityUtils.getLoginUser().getUser();
            userId = user.getUserId();
        } catch (Exception e) {
            userId = -1L;
        }
        return aiChatService.chatStream(message, userId);
    }

    @Operation(summary = "对话日志列表")
    @GetMapping("/logs")
    public AjaxResult logs(@RequestParam(defaultValue = "1") Integer pageNum,
                           @RequestParam(defaultValue = "10") Integer pageSize,
                           @RequestParam(required = false) String keyword,
                           @RequestParam(required = false) Integer markStatus) {
        return AjaxResult.success(aiChatService.getLogList(pageNum, pageSize, keyword, markStatus));
    }

    @Operation(summary = "对话日志详情")
    @GetMapping("/logs/{logId}")
    public AjaxResult logDetail(@PathVariable Long logId) {
        Map<String, Object> log = aiChatService.getLogDetailWithUserName(logId);
        return log != null ? AjaxResult.success(log) : AjaxResult.error("记录不存在");
    }

    @Operation(summary = "标记对话")
    @PutMapping("/logs/{logId}/mark")
    public AjaxResult markLog(@PathVariable Long logId, @RequestParam Integer markStatus) {
        return aiChatService.markLog(logId, markStatus) ? AjaxResult.success() : AjaxResult.error("标记失败");
    }

    @Operation(summary = "对话统计")
    @GetMapping("/logs/statistics")
    public AjaxResult statistics() {
        return AjaxResult.success(aiChatService.getStatistics());
    }
}
