package com.ruoyi.user_controller;

import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.service.IAiChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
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
        // RuoYi 自带的工具类，直接从 Token 中拿当前登录人 ID
        Long userId = null;
        try {
            SysUser user = SecurityUtils.getLoginUser().getUser();
            userId = user.getUserId();
        } catch (Exception e) {
            // 如果没登录，给个默认 -1 或者直接抛异常
            userId = -1L;
        }

        // 调用 Service 层
        return aiChatService.chatStream(message, userId);
    }

}
