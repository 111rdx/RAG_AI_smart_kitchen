package com.ruoyi.user_controller;

import com.mashang.domain.entity.AppLoginUser;
import com.ruoyi.common.core.domain.AjaxResult;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.domain.vo.RagResponseVO;
import com.ruoyi.service.IRagService;
import com.ruoyi.service.impl.RagServiceImpl;
import com.ruoyi.rag.*;
import com.ruoyi.rag.RagTypes.*;
import org.springframework.http.codec.ServerSentEvent;
import reactor.core.scheduler.Schedulers;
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
@RequestMapping({"/aiRag", "/ragWorkbench"})
@RequiredArgsConstructor
@Tag(name = "AI RAG 检索增强生成")
public class AiRagController {
    private final IRagService ragService;
    private final RagServiceImpl ragPipeline;
    private final RagEvaluator evaluator;
    private final RagProperties properties;
    private final org.springframework.beans.factory.ObjectProvider<RagIngestJobs> ingestJobs;
    private final DocumentParser parser;
    private final RagWorkbenchService workbench;

    @GetMapping("/workbench/config")
    @Operation(summary = "工作台运行参数（不包含密钥或服务地址）")
    public AjaxResult workbenchConfig() {
        return AjaxResult.success(workbench.config(getCurrentUserId()));
    }

    @GetMapping("/workbench/corpus")
    @Operation(summary = "当前用户已发布语料数量及版本指纹，用于评测复现")
    public AjaxResult corpusSnapshot() {
        return AjaxResult.success(workbench.corpus(getCurrentUserId()));
    }

    @GetMapping("/documents/{id}")
    @Operation(summary = "自己的文档：已索引片段、实际向量维度及前 8 维预览")
    public AjaxResult documentDetail(@PathVariable Long id) {
        return AjaxResult.success(workbench.document(id, getCurrentUserId()));
    }

    public record TaskView(String id, Long documentId, String indexName, String state, Integer attempts,
                           String errorCode, java.time.LocalDateTime createTime, java.time.LocalDateTime updateTime) {
        static TaskView of(com.ruoyi.domain.entity.RagIngestTask task) {
            return new TaskView(task.getId(), task.getDocumentId(), task.getIndexName(), task.getState(),
                    task.getAttempts(), task.getErrorCode(), task.getCreateTime(), task.getUpdateTime());
        }
    }

    @GetMapping("/tasks")
    @Operation(summary = "自己的最近 100 条异步任务")
    public AjaxResult tasks() {
        return AjaxResult.success(jobs().latest(getCurrentUserId()).stream().map(TaskView::of).toList());
    }

    private RagIngestJobs jobs() {
        RagIngestJobs jobs = ingestJobs.getIfAvailable();
        if (jobs == null) throw new IllegalStateException("请先启用 rag.ingest.enabled 并配置 RabbitMQ");
        return jobs;
    }

    @PostMapping("/tasks/text")
    @Operation(summary = "异步上传文本，返回任务与文档 ID")
    public AjaxResult enqueueText(@RequestBody TextDocument document) {
        Long owner = getCurrentUserId();
        return AjaxResult.success(TaskView.of(jobs().enqueue(document.title(), parser.text(document.content()), owner)));
    }

    @PostMapping("/tasks/file")
    @Operation(summary = "异步向量入库，文件解析先校验后创建任务")
    public AjaxResult enqueueFile(@RequestParam("file") MultipartFile file) {
        Long owner = getCurrentUserId();
        return AjaxResult.success(TaskView.of(jobs().enqueue(file.getOriginalFilename(), parser.parse(file), owner)));
    }

    @GetMapping("/tasks/{id}")
    @Operation(summary = "查询自己的异步任务状态")
    public AjaxResult task(@PathVariable String id) {
        var task = jobs().get(id, getCurrentUserId());
        return task == null ? AjaxResult.error("任务不存在") : AjaxResult.success(TaskView.of(task));
    }

    public record TextDocument(String title, String content) { }

    @PostMapping("/documents/text")
    @Operation(summary = "上传文本并返回文档 ID 与片段 ID")
    public AjaxResult uploadDetailed(@RequestBody TextDocument document) {
        return AjaxResult.success(ragPipeline.uploadTextDetailed(document.title(), document.content(), getCurrentUserId()));
    }

    @PostMapping("/documents/file")
    @Operation(summary = "上传文件并返回文档 ID 与片段 ID")
    public AjaxResult uploadFileDetailed(@RequestParam("file") MultipartFile file) {
        return AjaxResult.success(ragPipeline.uploadFileDetailed(file, getCurrentUserId()));
    }

    @PostMapping("/documents/{id}/reindex")
    @Operation(summary = "为自己的文档重新切分和索引，可迁移历史文档")
    public AjaxResult reindex(@PathVariable Long id) {
        return AjaxResult.success(ragPipeline.reindex(id, getCurrentUserId()));
    }

    @GetMapping("/documents")
    @Operation(summary = "自己的文档及入库状态，最多返回最近 100 条")
    public AjaxResult documents() {
        return AjaxResult.success(ragService.lambdaQuery().eq(RagDocument::getUserId, getCurrentUserId())
                .select(RagDocument::getId, RagDocument::getTitle, RagDocument::getStatus,
                        RagDocument::getIndexVersion, RagDocument::getCreateTime)
                .orderByDesc(RagDocument::getCreateTime).last("LIMIT 100").list());
    }

    private Long getCurrentUserId() {
        // /aiRag 继续走 App 安全链；/ragWorkbench 走现有后台 JWT 安全链。
        // 只从已经验证的登录主体取归属，不接受请求传入的用户 ID。
        var authentication = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) throw new ServiceException("请先登录后访问知识库", 401);
        Object principal = authentication.getPrincipal();
        Long userId = principal instanceof LoginUser admin ? admin.getUserId()
                : principal instanceof AppLoginUser app ? app.getUserId() : null;
        if (userId == null || userId <= 0) throw new ServiceException("请先登录后访问知识库", 401);
        return userId;
    }

    /**
     * 上传文档
     */
    @Operation(summary = "上传文档")
    @PostMapping("/upload")
    public AjaxResult uploadDocument(@RequestParam("file") MultipartFile file) {
        try {
            Long userId = getCurrentUserId();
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
    public AjaxResult ask(@RequestParam String question) {
        try {
            Long userId = getCurrentUserId();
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
    public Flux<String> askStream(@RequestParam String question) {
        try {
            Long userId = getCurrentUserId();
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
            List<RagDocument> documents = ragService.searchDocuments(query, getCurrentUserId());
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
            Boolean success = ragService.deleteDocument(id, getCurrentUserId());
            return success ? AjaxResult.success("删除成功") : AjaxResult.error("删除失败");
        } catch (Exception e) {
            log.error("删除失败", e);
            return AjaxResult.error("删除失败: " + e.getMessage());
        }
    }

    @Operation(summary = "检索诊断：模式、片段、排名、来源及分阶段耗时")
    @GetMapping("/retrieve")
    public AjaxResult retrieve(@RequestParam String query,
            @RequestParam(required = false) RagProperties.RetrievalMode mode,
            @RequestParam(required = false) Boolean rerank) {
        return AjaxResult.success(ragPipeline.retrieve(query, getCurrentUserId(), mode == null ? properties.getMode() : mode,
                rerank == null ? properties.getRerank().isEnabled() : rerank));
    }

    @Operation(summary = "带来源与拒答标记的同步问答")
    @PostMapping("/answer")
    public AjaxResult answer(@RequestParam String question) {
        return AjaxResult.success(ragPipeline.answer(question, getCurrentUserId()));
    }

    public record Question(String question) { }

    @Operation(summary = "结构化 SSE：sources、retrieval、delta、done、error")
    @PostMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<Object>> events(@RequestBody Question question) {
        Long owner = getCurrentUserId(); // 在切换线程前捕获已认证身份。
        return ragPipeline.events(question.question(), owner).subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(e -> Flux.just(new Event("error", java.util.Map.of("code", "RAG_FAILED", "message", "检索或生成失败"))))
                .map(event -> ServerSentEvent.builder(event.data()).event(event.type()).build());
    }

    @Operation(summary = "检索评测：只访问当前用户资料，不调用生成模型")
    @PostMapping("/evaluate")
    public AjaxResult evaluate(@RequestBody EvalRequest request) {
        return AjaxResult.success(evaluator.evaluate(request, getCurrentUserId()));
    }
}
