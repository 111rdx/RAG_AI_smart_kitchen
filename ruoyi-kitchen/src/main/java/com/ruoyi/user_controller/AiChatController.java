package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.service.IAiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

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
            userId = AppSecurityUtils.getAppUserId();
        } catch (Exception e) {
            userId = -1L;
        }
        return aiChatService.chatStream(message, userId);
    }

}
