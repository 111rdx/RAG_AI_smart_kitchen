package com.ruoyi.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@TableName("ai_model_config")
@Schema(description = "AI模型配置")
@AllArgsConstructor
@NoArgsConstructor
public class AiModelConfig {

    @Schema(description = "主键ID")
    @TableId(type = IdType.AUTO)
    private Long id;

    @Schema(description = "模型显示名称")
    private String modelName;

    @Schema(description = "提供商（如：Ollama、阿里云、DeepSeek、智谱AI、Moonshot）")
    private String provider;

    @Schema(description = "模型类型（聊天模型/识图模型）")
    private String modelType;

    @Schema(description = "API Key（Ollama可为空）")
    private String apiKey;

    @Schema(description = "API地址（如：http://localhost:11434）")
    private String baseUrl;

    @Schema(description = "实际模型标识（如：qwen-plus、llava、deepseek-chat）")
    private String model;

    @Schema(description = "温度（0-2，值越低输出越确定，值越高输出越随机）")
    private Double temperature;

    @Schema(description = "Top-P核采样参数（0-1）")
    private Double topP;

    @Schema(description = "最大Token数")
    private Integer maxTokens;

    @Schema(description = "重复惩罚（1.0-2.0，值越大越惩罚重复内容）")
    private Double repetitionPenalty;

    @Schema(description = "系统提示词（定义AI角色和行为）")
    private String systemPrompt;

    @Schema(description = "状态（0未启用 1启用）")
    private Integer status;

    @Schema(description = "创建时间")
    private Date createTime;

    @Schema(description = "更新时间")
    private Date updateTime;
}
