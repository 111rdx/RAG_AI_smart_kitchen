package com.ruoyi.service;

import com.ruoyi.domain.entity.AiModelConfig;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Tag(name = "AI模型工厂")
public class ChatModelFactory {

    public ChatModel createChatModel(AiModelConfig config) {
        if (config == null || config.getProvider() == null) {
            throw new IllegalArgumentException("模型配置不能为空");
        }

        String provider = config.getProvider();
        log.info("创建ChatModel, provider={}, model={}", provider, config.getModel());

        if ("Ollama".equalsIgnoreCase(provider)) {
            return createOllamaModel(config);
        } else {
            return createOpenAiCompatibleModel(config);
        }
    }

    public ChatClient createChatClient(AiModelConfig config) {
        ChatModel chatModel = createChatModel(config);
        ChatClient.Builder clientBuilder = ChatClient.builder(chatModel);
        if (config.getSystemPrompt() != null && !config.getSystemPrompt().isEmpty()) {
            clientBuilder.defaultSystem(config.getSystemPrompt());
        }
        return clientBuilder.build();
    }

    private ChatModel createOllamaModel(AiModelConfig config) {
        OllamaApi ollamaApi = new OllamaApi(config.getBaseUrl());
        OllamaOptions.Builder optionsBuilder = OllamaOptions.builder()
                .model(config.getModel());

        if (config.getTemperature() != null) {
            optionsBuilder.temperature(config.getTemperature());
        }
        if (config.getTopP() != null) {
            optionsBuilder.topP(config.getTopP());
        }
        if (config.getMaxTokens() != null) {
            optionsBuilder.numPredict(config.getMaxTokens());
        }
        if (config.getRepetitionPenalty() != null) {
            optionsBuilder.repeatPenalty(config.getRepetitionPenalty());
        }

        return OllamaChatModel.builder()
                .ollamaApi(ollamaApi)
                .defaultOptions(optionsBuilder.build())
                .build();
    }

    private ChatModel createOpenAiCompatibleModel(AiModelConfig config) {
        String apiKey = config.getApiKey();
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalArgumentException("OpenAI兼容模型需要配置API Key");
        }

        String baseUrl = config.getBaseUrl();
        if (baseUrl == null || baseUrl.isEmpty()) {
            baseUrl = "https://api.openai.com";
        }

        OpenAiApi openAiApi = new OpenAiApi(baseUrl, apiKey);

        OpenAiChatOptions.Builder optionsBuilder = OpenAiChatOptions.builder()
                .model(config.getModel());

        if (config.getTemperature() != null) {
            optionsBuilder.temperature(config.getTemperature());
        }
        if (config.getTopP() != null) {
            optionsBuilder.topP(config.getTopP());
        }
        if (config.getMaxTokens() != null) {
            optionsBuilder.maxTokens(config.getMaxTokens());
        }

        return OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(optionsBuilder.build())
                .build();
    }
}
