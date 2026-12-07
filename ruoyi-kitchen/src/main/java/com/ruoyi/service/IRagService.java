package com.ruoyi.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.domain.vo.RagResponseVO;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface IRagService extends IService<RagDocument> {

    /**
     * 上传文档并建立向量索引
     */
    Boolean uploadDocument(MultipartFile file, Long userId);

    /**
     * 上传文本内容并建立向量索引
     */
    Boolean uploadText(String title, String content, Long userId);

    /**
     * RAG 问答（同步）
     */
    String askQuestion(String question, Long userId);

    /**
     * RAG 问答（流式）
     */
    RagResponseVO askQuestionStream(String question, Long userId);

    /**
     * 搜索相关文档
     */
    List<RagDocument> searchDocuments(String query, Long userId);

    /**
     * 删除文档
     */
    Boolean deleteDocument(Long id, Long userId);
}
