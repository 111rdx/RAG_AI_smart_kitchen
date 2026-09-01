package com.ruoyi.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ruoyi.domain.entity.AiChatLog;
import com.ruoyi.domain.entity.AiModelConfig;
import com.ruoyi.mapper.AiChatMapper;
import com.ruoyi.service.ChatModelFactory;
import com.ruoyi.service.IAiChatService;
import com.ruoyi.service.IAiModelConfigService;
import jakarta.annotation.Resource;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

import java.util.*;

@Service
public class AiChatServiceImpl extends ServiceImpl<AiChatMapper, AiChatLog> implements IAiChatService {
    private final ChatClient.Builder chatClientBuilder;

    @Resource
    private AiChatMapper aiChatLogMapper;

    @Resource
    private IAiModelConfigService aiModelConfigService;

    @Resource
    private ChatModelFactory chatModelFactory;

    public AiChatServiceImpl(ChatClient.Builder builder) {
        this.chatClientBuilder = builder;
    }

    private ChatClient getChatClient() {
        try {
            AiModelConfig active = aiModelConfigService.getActiveModelByType("聊天模型");
            if (active != null && active.getBaseUrl() != null && active.getModel() != null) {
                return chatModelFactory.createChatClient(active);
            }
        } catch (Exception e) {
            // fall back to default
        }
        return chatClientBuilder.build();
    }

    private String getActiveModelName() {
        try {
            AiModelConfig active = aiModelConfigService.getActiveModelByType("聊天模型");
            if (active != null) {
                return active.getModelName() != null ? active.getModelName() : active.getModel();
            }
        } catch (Exception e) {
            // fall back to default
        }
        return "ollama";
    }

    @Override
    @Transactional
    public Flux<String> chatStream(String message, Long currentUserId) {
        StringBuilder fullResponse = new StringBuilder();
        ChatClient chatClient = getChatClient();
        String activeModelName = getActiveModelName();

        return chatClient.prompt()
                .user(message)
                .stream()
                .content()
                .doOnNext(chunk -> fullResponse.append(chunk))
                .doFinally(signalType -> {
                    AiChatLog log = new AiChatLog();
                    log.setUserId(currentUserId);
                    log.setUserMessage(message);
                    log.setAiResponse(fullResponse.toString());
                    log.setCreateTime(new Date());
                    log.setModelType("聊天模型");
                    log.setModelName(activeModelName);
                    log.setMarkStatus(0);
                    aiChatLogMapper.insert(log);
                });
    }

    @Override
    public Map<String, Object> getLogList(Integer pageNum, Integer pageSize, String keyword, Integer markStatus, Long userId) {
        Page<Map<String, Object>> page = new Page<>(pageNum, pageSize);
        IPage<Map<String, Object>> result = aiChatLogMapper.selectLogPage(page, keyword, markStatus, userId);

        Map<String, Object> map = new HashMap<>();
        map.put("rows", result.getRecords());
        map.put("total", result.getTotal());
        return map;
    }

    @Override
    public Map<String, Object> getLogDetailWithUserName(Long logId, Long userId) {
        return aiChatLogMapper.selectLogById(logId, userId);
    }

    @Override
    public AiChatLog getLogDetail(Long logId) {
        return this.getById(logId);
    }

    @Override
    public boolean markLog(Long logId, Integer markStatus, Long userId) {
        LambdaUpdateWrapper<AiChatLog> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(AiChatLog::getLogId, logId)
                .eq(userId != null, AiChatLog::getUserId, userId)
                .set(AiChatLog::getMarkStatus, markStatus);
        return this.update(wrapper);
    }

    @Override
    public Map<String, Object> getStatistics(Long userId) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        Date startOfDay = cal.getTime();

        long total = this.count(new LambdaQueryWrapper<AiChatLog>()
                .ge(AiChatLog::getCreateTime, startOfDay)
                .eq(userId != null, AiChatLog::getUserId, userId));
        long normal = this.count(new LambdaQueryWrapper<AiChatLog>()
                .ge(AiChatLog::getCreateTime, startOfDay)
                .eq(userId != null, AiChatLog::getUserId, userId)
                .eq(AiChatLog::getMarkStatus, 0));
        long warning = this.count(new LambdaQueryWrapper<AiChatLog>()
                .ge(AiChatLog::getCreateTime, startOfDay)
                .eq(userId != null, AiChatLog::getUserId, userId)
                .eq(AiChatLog::getMarkStatus, 1));
        long violation = this.count(new LambdaQueryWrapper<AiChatLog>()
                .ge(AiChatLog::getCreateTime, startOfDay)
                .eq(userId != null, AiChatLog::getUserId, userId)
                .eq(AiChatLog::getMarkStatus, 2));

        Map<String, Object> map = new HashMap<>();
        map.put("totalToday", total);
        map.put("normalToday", normal);
        map.put("warningToday", warning);
        map.put("violationToday", violation);
        return map;
    }
}
