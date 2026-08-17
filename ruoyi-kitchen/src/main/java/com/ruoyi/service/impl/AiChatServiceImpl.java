package com.ruoyi.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ruoyi.domain.entity.AiChatLog;
import com.ruoyi.mapper.AiChatMapper;
import com.ruoyi.service.IAiChatService;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.util.Date;

@Service
public class AiChatServiceImpl extends ServiceImpl<AiChatMapper, AiChatLog> implements IAiChatService {
    private final ChatClient chatClient;

    // 注入 Mapper
    @Resource
    private AiChatMapper aiChatLogMapper;

    // 注入 Spring AI 的 Client
    public AiChatServiceImpl(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    @Override
    @Transactional
    public Flux<String> chatStream(String message, Long currentUserId) {
        //创建一个 StringBuilder，用于收集所有流式片段，以便最后存库
        StringBuilder fullResponse = new StringBuilder();

        //调用大模型，并返回 Flux 流给前端，但同时要在 doOnNext 里偷偷收集数据
        return chatClient.prompt()
                .user(message)
                .stream()
                .content()
                .doOnNext(chunk -> {
                    // 每当 AI 吐出一个字/词时，往 StringBuilder 里追加
                    fullResponse.append(chunk);
                })
                .doFinally(signalType -> {
                    //当流式传输彻底结束时（AI 讲完了），执行存库操作！
                    AiChatLog log = new AiChatLog();
                    log.setUserId(currentUserId);
                    log.setUserMessage(message);
                    log.setAiResponse(fullResponse.toString()); // 把完整回答放进去
                    log.setCreateTime(new Date());

                    aiChatLogMapper.insert(log); // 插入数据库
                    System.out.println(" 已保存 AI 对话记录到数据库，长度：" + fullResponse.length());
                });
    }
}
