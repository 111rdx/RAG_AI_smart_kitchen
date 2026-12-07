package com.ruoyi.rag;

import java.util.List;
import java.util.Map;

public final class RagTypes {
    private RagTypes() { }
    public record Section(String heading, Integer page, String text) { }
    public record Chunk(String chunkId, Long documentId, Long ownerId, String version,
                        String title, String heading, Integer page, String content) { }
    public record Hit(Chunk chunk, double score, Double rerankScore) { }
    public record Source(String sourceId, String chunkId, Long documentId, String title,
                         String heading, Integer page, String content) { }
    public record Retrieval(List<Hit> hits, List<Source> sources, String mode, boolean reranked,
                            String index, String embeddingModel, Map<String, Long> timingsMs) { }
    public record Answer(String answer, List<Source> sources, boolean abstained,
                         boolean citationsValid, Retrieval retrieval) { }
    public record Event(String type, Object data) { }
    public record EvalCase(String id, String question, List<String> relevantChunkIds) { }
    public record EvalRequest(List<EvalCase> cases, List<RagProperties.RetrievalMode> modes, boolean rerank) { }
    public record EvalRow(String caseId, String mode, List<String> retrievedChunkIds,
                          Double hitAtK, Double recallAtK, Double reciprocalRank, Double ndcgAtK,
                          boolean noEvidence, long elapsedMs) { }
    public record EvalReport(String index, String embeddingModel, String splitMode, int chunkSize,
                             int overlap, int topK, boolean rerank, List<EvalRow> rows,
                             Map<String, Map<String, Double>> averages) { }
}
