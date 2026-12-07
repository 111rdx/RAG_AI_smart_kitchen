package com.ruoyi.rag;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Data
@Component
@Validated
@ConfigurationProperties(prefix = "rag")
public class RagProperties {
    @Min(64) @Max(8000) private int chunkSize = 500;
    @Min(0) private int chunkOverlap = 80;
    @Min(1) @Max(20) private int topK = 5;
    @Min(1) @Max(100) private int candidateK = 30;
    @Min(1) @Max(1000) private int rrfConstant = 60;
    @Min(1000) @Max(60000) private int contextChars = 8000;
    @Min(1) @Max(16384) private int maxTokens = 1024;
    @Min(1) @Max(1000000) private int maxDocumentChars = 200000;
    @Min(1) @Max(1000) private int maxChunks = 500;
    @Min(1) @Max(50) private int maxFileMb = 10;
    @Min(1) private int generationTimeoutSeconds = 120;
    @NotBlank private String index = "ms_rag_chunks_v1";
    @NotBlank private String analyzer = "smartcn";
    private RetrievalMode mode = RetrievalMode.HYBRID;
    private SplitMode splitMode = SplitMode.STRUCTURE;
    @Valid private Embedding embedding = new Embedding();
    @Valid private Rerank rerank = new Rerank();
    @Valid private Ingest ingest = new Ingest();

    @AssertTrue(message = "chunk-overlap 必须小于 chunk-size，candidate-k 必须不小于 top-k")
    public boolean isCoherent() { return chunkOverlap < chunkSize && candidateK >= topK; }

    public enum RetrievalMode { LIKE, BM25, VECTOR, HYBRID }
    public enum SplitMode { FIXED, STRUCTURE }

    @Data public static class Embedding {
        @NotBlank private String provider = "ollama";
        @NotBlank private String url = "http://localhost:11434/api/embed";
        @NotBlank private String model = "bge-m3";
        @Min(1) @Max(8192) private int dimensions = 1024;
        private String apiKey = "";
        private String queryPrefix = "";
        private String documentPrefix = "";
        @NotBlank private String revision = "v1";
        @Min(1) @Max(64) private int batchSize = 16;
        @Min(1) @Max(300) private int timeoutSeconds = 60;
    }
    @Data public static class Rerank {
        private boolean enabled;
        private String url = "";
        private String model = "";
        private String apiKey = "";
        @Min(1) @Max(120) private int timeoutSeconds = 20;
        // 原始服务分数阈值，仅在对应模型和测试集上校准后启用。
        private Double minScore;
    }
    @Data public static class Ingest {
        private boolean enabled;
        @Min(1) @Max(10) private int maxAttempts = 3;
        @Min(60) @Max(3600) private int leaseSeconds = 180;
    }
}
