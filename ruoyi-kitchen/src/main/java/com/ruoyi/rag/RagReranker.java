package com.ruoyi.rag;

import com.fasterxml.jackson.databind.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ruoyi.rag.RagTypes.*;

/** Jina/Cohere 风格契约：results:[{index,relevance_score}]，必须返回全部候选。 */
@Service
@RequiredArgsConstructor
public class RagReranker {
    private final RagProperties properties;
    private final ObjectMapper mapper;
    public List<Hit> rerank(String question, List<Hit> hits) {
        if (hits.isEmpty()) return hits;
        var c = properties.getRerank();
        if (!c.isEnabled() || c.getUrl().isBlank() || c.getModel().isBlank()) {
            throw new IllegalStateException("重排未配置，请配置 rag.rerank 或关闭本次重排");
        }
        Object body = Map.of("model", c.getModel(), "query", question,
                "documents", hits.stream().map(h -> h.chunk().title() + "\n" + h.chunk().content()).toList(),
                "top_n", hits.size());
        JsonNode result = RagHttp.post(mapper, c.getUrl(), c.getApiKey(), c.getTimeoutSeconds(), body).path("results");
        if (!result.isArray() || result.size() != hits.size()) throw new IllegalStateException("重排服务必须返回全部候选");
        Set<Integer> seen = new HashSet<>();
        List<Hit> ordered = new ArrayList<>();
        for (JsonNode item : result) {
            int index = item.path("index").asInt(-1);
            double score = item.path("relevance_score").asDouble(Double.NaN);
            if (index < 0 || index >= hits.size() || !seen.add(index) || !Double.isFinite(score)) {
                throw new IllegalStateException("重排响应不合法");
            }
            Hit hit = hits.get(index);
            if (c.getMinScore() == null || score >= c.getMinScore()) ordered.add(new Hit(hit.chunk(), hit.score(), score));
        }
        ordered.sort(Comparator.comparingDouble((Hit h) -> h.rerankScore()).reversed()
                .thenComparing(h -> h.chunk().chunkId()));
        return ordered;
    }
}
