package com.ruoyi.rag;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ruoyi.rag.RagTypes.*;

@Service
@RequiredArgsConstructor
public class RagEvaluator {
    private final RagRetriever retriever;
    private final RagProperties properties;
    private final RagIndexService index;

    public EvalReport evaluate(EvalRequest request, Long user) {
        RagRetriever.requireUser(user);
        if (request == null || request.cases() == null || request.cases().isEmpty() || request.cases().size() > 50
                || request.modes() == null || request.modes().isEmpty() || request.modes().size() > 4) {
            throw new IllegalArgumentException("评测须提供 1-50 个问题及 1-4 种模式");
        }
        Set<String> ids = new HashSet<>();
        for (EvalCase item : request.cases()) {
            if (item == null || item.id() == null || !ids.add(item.id()) || item.relevantChunkIds() == null
                    || item.relevantChunkIds().size() > 500 || item.relevantChunkIds().stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("评测 ID 须唯一，相关片段标签须显式提供（无答案用空列表）");
            }
        }
        List<EvalRow> rows = new ArrayList<>();
        Map<String, Map<String, Double>> averages = new LinkedHashMap<>();
        for (var mode : new LinkedHashSet<>(request.modes())) {
            if (mode == null) throw new IllegalArgumentException("评测模式不能为空");
            List<EvalRow> modeRows = new ArrayList<>();
            for (EvalCase item : request.cases()) {
                long started = System.nanoTime();
                Retrieval result = retriever.retrieve(item.question(), user, mode, request.rerank());
                List<String> retrieved = result.hits().stream().map(h -> h.chunk().chunkId()).toList();
                modeRows.add(metrics(item.id(), mode.name(), retrieved, new HashSet<>(item.relevantChunkIds()),
                        result.sources().isEmpty(), (System.nanoTime() - started) / 1_000_000));
            }
            rows.addAll(modeRows);
            var judged = modeRows.stream().filter(r -> r.hitAtK() != null).toList();
            Map<String, Double> summary = new LinkedHashMap<>();
            summary.put("answerableCases", (double) judged.size());
            if (!judged.isEmpty()) {
                summary.put("hitAtK", judged.stream().mapToDouble(EvalRow::hitAtK).average().orElseThrow());
                summary.put("recallAtK", judged.stream().mapToDouble(EvalRow::recallAtK).average().orElseThrow());
                summary.put("mrrAtK", judged.stream().mapToDouble(EvalRow::reciprocalRank).average().orElseThrow());
                summary.put("ndcgAtK", judged.stream().mapToDouble(EvalRow::ndcgAtK).average().orElseThrow());
            }
            summary.put("meanElapsedMs", modeRows.stream().mapToLong(EvalRow::elapsedMs).average().orElseThrow());
            summary.put("noEvidenceRate", modeRows.stream().filter(EvalRow::noEvidence).count() / (double) modeRows.size());
            averages.put(mode.name(), summary);
        }
        return new EvalReport(index.indexName(), properties.getEmbedding().getModel(), properties.getSplitMode().name(),
                properties.getChunkSize(), properties.getChunkOverlap(), properties.getTopK(), request.rerank(), rows, averages);
    }

    /** Binary relevance；空标签不把无答案样本伪装成召回率 0 或 1。 */
    public static EvalRow metrics(String id, String mode, List<String> retrieved, Set<String> relevant,
                                  boolean noEvidence, long elapsed) {
        if (relevant.isEmpty()) return new EvalRow(id, mode, retrieved, null, null, null, null, noEvidence, elapsed);
        int matched = 0;
        double rr = 0, dcg = 0, ideal = 0;
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < retrieved.size(); i++) {
            if (relevant.contains(retrieved.get(i)) && seen.add(retrieved.get(i))) {
                matched++;
                if (rr == 0) rr = 1.0 / (i + 1);
                dcg += 1.0 / (Math.log(i + 2) / Math.log(2));
            }
        }
        for (int i = 0; i < Math.min(relevant.size(), retrieved.size()); i++) ideal += 1.0 / (Math.log(i + 2) / Math.log(2));
        return new EvalRow(id, mode, retrieved, matched > 0 ? 1.0 : 0.0, matched / (double) relevant.size(),
                rr, ideal == 0 ? 0 : dcg / ideal, noEvidence, elapsed);
    }
}
