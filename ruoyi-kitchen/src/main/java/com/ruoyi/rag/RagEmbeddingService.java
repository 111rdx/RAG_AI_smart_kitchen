package com.ruoyi.rag;

import com.fasterxml.jackson.databind.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** 独立检索模型配置，避免使用默认聊天模型做 Embedding。 */
@Service
@RequiredArgsConstructor
public class RagEmbeddingService {
    private final RagProperties properties;
    private final ObjectMapper mapper;

    public String fingerprint() {
        var c = properties.getEmbedding();
        String identity = String.join("|", c.getProvider(), c.getUrl(), c.getModel(), c.getRevision(),
                "" + c.getDimensions(), c.getQueryPrefix(), c.getDocumentPrefix(), properties.getAnalyzer(),
                properties.getSplitMode().name(), "" + properties.getChunkSize(), "" + properties.getChunkOverlap());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(identity.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    public List<Float> query(String question) { return embed(List.of(question), true).get(0); }

    public List<List<Float>> embed(List<String> texts, boolean query) {
        var c = properties.getEmbedding();
        List<List<Float>> result = new ArrayList<>();
        for (int start = 0; start < texts.size(); start += c.getBatchSize()) {
            List<String> batch = texts.subList(start, Math.min(texts.size(), start + c.getBatchSize())).stream()
                    .map(t -> (query ? c.getQueryPrefix() : c.getDocumentPrefix()) + t).toList();
            boolean ollama = "ollama".equalsIgnoreCase(c.getProvider());
            if (!ollama && !"openai".equalsIgnoreCase(c.getProvider())) throw new IllegalArgumentException("Embedding provider 仅支持 ollama/openai");
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", c.getModel()); body.put("input", batch);
            if (ollama) body.put("truncate", false);
            JsonNode response = RagHttp.post(mapper, c.getUrl(), c.getApiKey(), c.getTimeoutSeconds(), body);
            List<JsonNode> arrays = new ArrayList<>();
            if (ollama) {
                JsonNode embeddings = response.path("embeddings");
                if (!embeddings.isArray()) throw new IllegalStateException("Embedding 响应缺少 embeddings");
                embeddings.forEach(arrays::add);
            } else {
                JsonNode data = response.path("data");
                if (!data.isArray() || data.size() != batch.size()) throw new IllegalStateException("Embedding 数量错误");
                JsonNode[] ordered = new JsonNode[batch.size()];
                for (JsonNode item : data) {
                    int index = item.path("index").asInt(-1);
                    if (index < 0 || index >= ordered.length || ordered[index] != null) throw new IllegalStateException("Embedding index 错误");
                    ordered[index] = item.path("embedding");
                }
                arrays.addAll(Arrays.asList(ordered));
            }
            if (arrays.size() != batch.size()) throw new IllegalStateException("Embedding 数量错误");
            for (JsonNode vector : arrays) result.add(validate(vector));
        }
        return result;
    }

    private List<Float> validate(JsonNode vector) {
        if (vector == null || !vector.isArray() || vector.size() != properties.getEmbedding().getDimensions()) {
            throw new IllegalStateException("Embedding 维度不匹配，请检查模型与 rag.embedding.dimensions");
        }
        List<Float> values = new ArrayList<>();
        double norm = 0;
        for (JsonNode node : vector) {
            float value = (float) node.asDouble(Double.NaN);
            if (!node.isNumber() || !Float.isFinite(value)) throw new IllegalStateException("Embedding 包含无效值");
            norm += (double) value * value; values.add(value);
        }
        if (norm == 0) throw new IllegalStateException("Embedding 不能是零向量");
        return values;
    }
}
