package com.ruoyi.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ruoyi.domain.entity.AiChatLog;
import com.ruoyi.domain.entity.AiModelConfig;
import com.ruoyi.mapper.AiChatMapper;
import com.ruoyi.mapper.AiModelConfigMapper;
import com.ruoyi.service.ChatModelFactory;
import com.ruoyi.service.IAiModelConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
public class AiModelConfigServiceImpl extends ServiceImpl<AiModelConfigMapper, AiModelConfig> implements IAiModelConfigService {

    private final ChatModelFactory chatModelFactory;
    private final AiChatMapper aiChatMapper;

    public AiModelConfigServiceImpl(ChatModelFactory chatModelFactory, AiChatMapper aiChatMapper) {
        this.chatModelFactory = chatModelFactory;
        this.aiChatMapper = aiChatMapper;
    }

    @Override
    public List<AiModelConfig> getModelList() {
        return this.list(new LambdaQueryWrapper<AiModelConfig>()
                .orderByDesc(AiModelConfig::getStatus)
                .orderByDesc(AiModelConfig::getCreateTime));
    }

    @Override
    public boolean addModel(AiModelConfig modelConfig) {
        modelConfig.setStatus(0);
        modelConfig.setCreateTime(new Date());
        return this.save(modelConfig);
    }

    @Override
    public boolean updateModel(AiModelConfig modelConfig) {
        modelConfig.setUpdateTime(new Date());
        return this.updateById(modelConfig);
    }

    @Override
    @Transactional
    public boolean enableModel(Long modelId) {
        AiModelConfig target = this.getById(modelId);
        if (target == null) {
            return false;
        }

        String modelType = target.getModelType();
        if (modelType != null) {
            this.update(new LambdaUpdateWrapper<AiModelConfig>()
                    .eq(AiModelConfig::getModelType, modelType)
                    .eq(AiModelConfig::getStatus, 1)
                    .set(AiModelConfig::getStatus, 0));
        }

        return this.update(new LambdaUpdateWrapper<AiModelConfig>()
                .eq(AiModelConfig::getId, modelId)
                .set(AiModelConfig::getStatus, 1)
                .set(AiModelConfig::getUpdateTime, new Date()));
    }

    @Override
    public AiModelConfig getActiveModel() {
        return this.getOne(new LambdaQueryWrapper<AiModelConfig>()
                .eq(AiModelConfig::getStatus, 1)
                .last("LIMIT 1"));
    }

    @Override
    public AiModelConfig getActiveModelByType(String modelType) {
        return this.getOne(new LambdaQueryWrapper<AiModelConfig>()
                .eq(AiModelConfig::getStatus, 1)
                .eq(AiModelConfig::getModelType, modelType)
                .last("LIMIT 1"));
    }

    @Override
    public boolean testConnection(Long modelId) {
        AiModelConfig config = this.getById(modelId);
        if (config == null || config.getBaseUrl() == null || config.getBaseUrl().isEmpty()) {
            return false;
        }
        try {
            String provider = config.getProvider();
            String baseUrl = config.getBaseUrl();

            String testUrl;
            if ("Ollama".equalsIgnoreCase(provider)) {
                testUrl = baseUrl.endsWith("/") ? baseUrl + "api/tags" : baseUrl + "/api/tags";
            } else {
                testUrl = baseUrl.endsWith("/") ? baseUrl + "models" : baseUrl + "/models";
            }

            java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(testUrl).openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestMethod("GET");

            if (!"Ollama".equalsIgnoreCase(provider) && config.getApiKey() != null) {
                conn.setRequestProperty("Authorization", "Bearer " + config.getApiKey());
            }

            int code = conn.getResponseCode();
            conn.disconnect();
            return code == 200;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public String testPrompt(Long modelId, String testMessage) {
        AiModelConfig config = this.getById(modelId);
        if (config == null) {
            throw new RuntimeException("模型配置不存在");
        }
        if (config.getBaseUrl() == null || config.getModel() == null) {
            throw new RuntimeException("模型配置不完整，请检查 Base URL 和模型标识");
        }
        if (!"Ollama".equalsIgnoreCase(config.getProvider())
                && (config.getApiKey() == null || config.getApiKey().isEmpty())) {
            throw new RuntimeException("该模型需要配置 API Key");
        }

        try {
            ChatClient chatClient = chatModelFactory.createChatClient(config);
            String response = chatClient.prompt()
                    .user(testMessage)
                    .call()
                    .content();

            AiChatLog chatLog = new AiChatLog();
            chatLog.setUserMessage(testMessage);
            chatLog.setAiResponse(response);
            chatLog.setModelType(config.getModelType());
            chatLog.setModelName(config.getModelName());
            chatLog.setMarkStatus(0);
            chatLog.setCreateTime(new Date());
            aiChatMapper.insert(chatLog);

            return response;
        } catch (Exception e) {
            log.error("Prompt测试失败, modelId={}, message={}", modelId, testMessage, e);
            throw new RuntimeException("测试失败: " + e.getMessage());
        }
    }

    @Override
    public Map<String, Object> getUsageStatistics(Long modelId) {
        AiModelConfig config = this.getById(modelId);
        Map<String, Object> stats = new HashMap<>();
        if (config == null) {
            stats.put("totalCalls", 0);
            stats.put("todayCalls", 0);
            stats.put("weekCalls", 0);
            stats.put("avgTokenConsumed", 0);
            stats.put("lastCallTime", null);
            return stats;
        }

        String modelName = config.getModelName();

        Long totalCalls = aiChatMapper.selectCount(new LambdaQueryWrapper<AiChatLog>()
                .eq(AiChatLog::getModelName, modelName));

        Date todayStart = getTodayStart();
        Date todayEnd = getTodayEnd();
        Long todayCalls = aiChatMapper.selectCount(new LambdaQueryWrapper<AiChatLog>()
                .eq(AiChatLog::getModelName, modelName)
                .ge(AiChatLog::getCreateTime, todayStart)
                .le(AiChatLog::getCreateTime, todayEnd));

        Date weekStart = getWeekStart();
        Long weekCalls = aiChatMapper.selectCount(new LambdaQueryWrapper<AiChatLog>()
                .eq(AiChatLog::getModelName, modelName)
                .ge(AiChatLog::getCreateTime, weekStart));

        List<AiChatLog> logs = aiChatMapper.selectList(new LambdaQueryWrapper<AiChatLog>()
                .eq(AiChatLog::getModelName, modelName)
                .isNotNull(AiChatLog::getTokenConsumed)
                .gt(AiChatLog::getTokenConsumed, 0));
        double avgToken = logs.isEmpty() ? 0 :
                logs.stream().mapToInt(l -> l.getTokenConsumed() != null ? l.getTokenConsumed() : 0).average().orElse(0);

        AiChatLog lastLog = aiChatMapper.selectOne(new LambdaQueryWrapper<AiChatLog>()
                .eq(AiChatLog::getModelName, modelName)
                .orderByDesc(AiChatLog::getCreateTime)
                .last("LIMIT 1"));

        stats.put("totalCalls", totalCalls);
        stats.put("todayCalls", todayCalls);
        stats.put("weekCalls", weekCalls);
        stats.put("avgTokenConsumed", (int) avgToken);
        stats.put("lastCallTime", lastLog != null ? lastLog.getCreateTime() : null);

        return stats;
    }

    private Date getTodayStart() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    private Date getTodayEnd() {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTime();
    }

    private Date getWeekStart() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_MONTH, -7);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }
}
