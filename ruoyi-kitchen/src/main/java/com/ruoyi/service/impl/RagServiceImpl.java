package com.ruoyi.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.domain.vo.RagResponseVO;
import com.ruoyi.mapper.RagDocumentMapper;
import com.ruoyi.service.IRagService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
public class RagServiceImpl extends ServiceImpl<RagDocumentMapper , RagDocument> implements IRagService {


    private final ChatClient chatClient;
    private final EmbeddingModel embeddingModel;

    public RagServiceImpl(ChatClient.Builder chatClientBuilder, EmbeddingModel embeddingModel) {
        this.chatClient = chatClientBuilder.build();
        this.embeddingModel = embeddingModel;
    }

    @Value("${rag.top-k:3}")
    private int topK;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean uploadDocument(MultipartFile file, Long userId) {
        try {
            // 1. 读取文件内容
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            String title = file.getOriginalFilename();

            return uploadText(title, content, userId);

        } catch (IOException e) {
            log.error("读取文件失败", e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean uploadText(String title, String content, Long userId) {
        try {
            // 1. 保存文档
            RagDocument document = new RagDocument();
            document.setTitle(title);
            document.setContent(content);
            document.setUserId(userId);
            document.setStatus(1);
            document.setCreateTime(LocalDateTime.now());
            this.save(document);

            // 2. 生成嵌入向量并存储（如果使用向量数据库）
            // 这里可以调用 embeddingClient 生成向量并存储到向量数据库

            log.info("文档上传成功: {}, userId: {}", title, userId);
            return true;

        } catch (Exception e) {
            log.error("上传文档失败", e);
            return false;
        }
    }

    @Override
    public String askQuestion(String question, Long userId) {
        // 1. 搜索相关文档
        List<RagDocument> documents = searchDocuments(question);

        // 2. 构建上下文
        String context = buildContext(documents);

        // 3. 构建提示词
        String systemPrompt = String.format(
                "你是一个智能助手，请根据以下参考内容回答用户的问题。\n" +
                        "如果参考内容中没有相关信息，请如实告知用户。\n\n" +
                        "参考内容：\n%s",
                context
        );

        UserMessage userMessage = new UserMessage(question);
        SystemMessage systemMessage = new SystemMessage(systemPrompt);

        // 4. 调用 AI
        String response = chatClient.prompt()
                .messages(systemMessage, userMessage)
                .call()
                .content();

        // 5. 保存对话记录
        log.info("RAG 问答完成，userId: {}, question: {}", userId, question);

        return response;
    }

    @Override
    public RagResponseVO askQuestionStream(String question, Long userId) {
        // 1. 搜索相关文档
        List<RagDocument> documents = searchDocuments(question);

        // 2. 构建上下文
        String context = buildContext(documents);

        // 3. 构建提示词
        String systemPrompt = String.format(
                "你是一个智能助手，请根据以下参考内容回答用户的问题。\n" +
                        "如果参考内容中没有相关信息，请如实告知用户。\n\n" +
                        "参考内容：\n%s",
                context
        );

        UserMessage userMessage = new UserMessage(question);
        SystemMessage systemMessage = new SystemMessage(systemPrompt);

        // 4. 流式调用
        var flux = chatClient.prompt()
                .messages(systemMessage, userMessage)
                .stream()
                .content();

        // 5. 返回结果
        return RagResponseVO.builder()
                .question(question)
                .references(documents)
                .stream(flux)
                .build();
    }

    @Override
    public List<RagDocument> searchDocuments(String query) {
        LambdaQueryWrapper<RagDocument> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.like(RagDocument::getContent, query)
                        .or()
                        .like(RagDocument::getTitle, query))
                .eq(RagDocument::getStatus, 1)
                .orderByDesc(RagDocument::getCreateTime)
                .last("LIMIT " + topK);

        return this.list(wrapper);
    }

    /**
     * 构建上下文
     */
    private String buildContext(List<RagDocument> documents) {
        if (documents == null || documents.isEmpty()) {
            return "（暂无相关参考内容）";
        }

        StringBuilder context = new StringBuilder();
        for (int i = 0; i < documents.size(); i++) {
            RagDocument doc = documents.get(i);
            context.append("【文档").append(i + 1).append("】")
                    .append("标题：").append(doc.getTitle()).append("\n")
                    .append("内容：").append(doc.getContent()).append("\n\n");
        }
        return context.toString();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteDocument(Long id) {
        return this.removeById(id);
    }
}
