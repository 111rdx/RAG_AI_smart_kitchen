package com.ruoyi.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ruoyi.domain.entity.AiModelConfig;

import java.util.List;
import java.util.Map;

/**
 * AI模型配置服务接口
 */
public interface IAiModelConfigService extends IService<AiModelConfig> {

    /**
     * 查询所有模型配置（按状态和创建时间排序）
     */
    List<AiModelConfig> getModelList();

    /**
     * 新增模型配置
     */
    boolean addModel(AiModelConfig modelConfig);

    /**
     * 编辑模型配置
     */
    boolean updateModel(AiModelConfig modelConfig);

    /**
     * 启用指定模型（同类型其他模型自动禁用）
     */
    boolean enableModel(Long modelId);

    /**
     * 获取当前启用的模型
     */
    AiModelConfig getActiveModel();

    /**
     * 按模型类型获取启用的模型
     *
     * @param modelType 模型类型（聊天模型/识图模型）
     */
    AiModelConfig getActiveModelByType(String modelType);

    /**
     * 测试模型连接（仅检查HTTP连通性）
     */
    boolean testConnection(Long modelId);

    /**
     * 测试模型对话（发送测试消息，返回AI实际响应）
     */
    String testPrompt(Long modelId, String testMessage);

    /**
     * 获取模型使用统计
     */
    Map<String, Object> getUsageStatistics(Long modelId);
}
