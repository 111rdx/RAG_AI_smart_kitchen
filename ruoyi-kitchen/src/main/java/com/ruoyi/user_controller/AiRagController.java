package com.ruoyi.user_controller;

import com.mashang.service.utils.AppSecurityUtils;
import com.ruoyi.common.annotation.Anonymous;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.domain.vo.RagResponseVO;
import com.ruoyi.service.IRagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/aiRag")
@RequiredArgsConstructor
@Tag(name = "AI RAG 检索增强生成")
public class AiRagController {
    private final IRagService ragService;

    private Long getCurrentUserId() {
        Long userId = AppSecurityUtils.getAppUserId();
        return userId != null ? userId : -1L;
    }

    /**
     * 上传文档
     */
    @Operation(summary = "上传文档")
    @PostMapping("/upload")
    public AjaxResult uploadDocument(@RequestParam("file") MultipartFile file) {
        try {
            Long userId = AppSecurityUtils.getAppUserId();
            Boolean success = ragService.uploadDocument(file, userId);
            return success ? AjaxResult.success("上传成功") : AjaxResult.error("上传失败");
        } catch (Exception e) {
            log.error("上传文档失败", e);
            return AjaxResult.error("上传失败: " + e.getMessage());
        }
    }

    /**
     * 上传文本
     */
    @Operation(summary = "上传文本")
    @PostMapping("/upload/text")
    public AjaxResult uploadText(@RequestParam String title, @RequestParam String content) {
        try {
            Long userId = AppSecurityUtils.getAppUserId();
            Long userId = getCurrentUserId();
            Boolean success = ragService.uploadText(title, content, userId);
            return success ? AjaxResult.success("上传成功") : AjaxResult.error("上传失败");
        } catch (Exception e) {
            log.error("上传文本失败", e);
            return AjaxResult.error("上传失败: " + e.getMessage());
        }
    }

    /**
     * RAG 问答（同步）
     */
    @Operation(summary = "RAG 问答（同步）")
    @PostMapping("/ask")
    @Anonymous
    public AjaxResult ask(@RequestParam String question) {
        try {
            Long userId = getCurrentUserId();
            Long userId = AppSecurityUtils.getAppUserId();
            String answer = ragService.askQuestion(question, userId);
            return AjaxResult.success(answer);
        } catch (Exception e) {
            log.error("RAG 问答失败", e);
            return AjaxResult.error("问答失败: " + e.getMessage());
        }
    }

    /**
     * RAG 问答（流式）
     */
    @Operation(summary = "RAG 问答（流式）")
    @GetMapping(value = "/ask-stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Anonymous
    public Flux<String> askStream(@RequestParam String question) {
        try {
            Long userId = getCurrentUserId();
            Long userId = AppSecurityUtils.getAppUserId();
            RagResponseVO response = ragService.askQuestionStream(question, userId);
            return response.getStream();
        } catch (Exception e) {
            log.error("RAG 流式问答失败", e);
            return Flux.just("问答失败: " + e.getMessage());
        }
    }

    /**
     * 搜索文档
     */
    @Operation(summary = "搜索文档")
    @GetMapping("/search")
    public AjaxResult search(@RequestParam String query) {
        try {
            List<RagDocument> documents = ragService.searchDocuments(query);
            return AjaxResult.success(documents);
        } catch (Exception e) {
            log.error("搜索失败", e);
            return AjaxResult.error("搜索失败: " + e.getMessage());
        }
    }

    /**
     * 删除文档
     */
    @Operation(summary = "删除文档")
    @DeleteMapping("/{id}")
    public AjaxResult delete(@PathVariable Long id) {
        try {
            Boolean success = ragService.deleteDocument(id);
            return success ? AjaxResult.success("删除成功") : AjaxResult.error("删除失败");
        } catch (Exception e) {
            log.error("删除失败", e);
            return AjaxResult.error("删除失败: " + e.getMessage());
        }
    }
}
