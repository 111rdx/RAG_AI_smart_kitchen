package com.ruoyi.rag;

import com.fasterxml.jackson.databind.*;
import lombok.RequiredArgsConstructor;
import org.elasticsearch.client.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.util.*;
import static com.ruoyi.rag.RagTypes.*;

/** 使用独立索引，模型/切分配置指纹隔离，ES 原生 BM25 与过滤后的 HNSW。 */
@Service
public class RagIndexService {
    private final ObjectProvider<RestClient> clients;
    private final ObjectMapper mapper;
    private final RagProperties properties;
    private final RagEmbeddingService embeddings;
    public RagIndexService(@Qualifier("searchRestClient") ObjectProvider<RestClient> clients,
                           ObjectMapper mapper, RagProperties properties, RagEmbeddingService embeddings) {
        this.clients = clients; this.mapper = mapper; this.properties = properties; this.embeddings = embeddings;
    }
    public String indexName() { return properties.getIndex() + "_" + embeddings.fingerprint(); }

    /** 只查看当前用户、当前发布版本在当前配置索引内实际存储的片段。 */
    public List<IndexedChunk> documentChunks(Long documentId, Long ownerId, String version) {
        RagRetriever.requireUser(ownerId);
        if (version == null || version.isBlank() || !exists()) return List.of();
        var response = execute(jsonRequest("POST", "/" + indexName() + "/_search", Map.of(
                "size", properties.getMaxChunks(),
                "query", Map.of("bool", Map.of("filter", List.of(term("documentId", documentId),
                        term("ownerId", ownerId), versionTerm(version)))))));
        List<IndexedChunk> chunks = new ArrayList<>();
        for (JsonNode hit : response.path("hits").path("hits")) {
            var source = (com.fasterxml.jackson.databind.node.ObjectNode) hit.path("_source").deepCopy();
            JsonNode vector = source.remove("embedding");
            List<Float> preview = new ArrayList<>();
            if (vector != null && vector.isArray()) {
                for (int i = 0; i < Math.min(8, vector.size()); i++) preview.add(vector.get(i).floatValue());
            }
            try {
                chunks.add(new IndexedChunk(mapper.treeToValue(source, Chunk.class),
                        vector != null && vector.isArray() ? vector.size() : 0, preview));
            } catch (IOException e) { throw new IllegalStateException("索引结构不兼容", e); }
        }
        chunks.sort(Comparator.comparingInt(item -> Integer.parseInt(item.chunk().chunkId().split(":")[1])));
        return chunks;
    }

    public record IndexedChunk(Chunk chunk, int dimensions, List<Float> vectorPreview) { }

    public void index(List<Chunk> chunks, List<List<Float>> vectors) {
        if (chunks.size() != vectors.size()) throw new IllegalArgumentException("片段与向量数量不匹配");
        ensureIndex();
        for (int start = 0; start < chunks.size(); start += 64) {
            StringBuilder ndjson = new StringBuilder();
            for (int i = start; i < Math.min(chunks.size(), start + 64); i++) {
                Chunk chunk = chunks.get(i);
                try {
                    ndjson.append(mapper.writeValueAsString(Map.of("index", Map.of("_index", indexName(),
                            "_id", chunk.version() + ":" + chunk.chunkId())))).append('\n');
                    var node = mapper.valueToTree(chunk);
                    ((com.fasterxml.jackson.databind.node.ObjectNode) node).set("embedding", mapper.valueToTree(vectors.get(i)));
                    ndjson.append(mapper.writeValueAsString(node)).append('\n');
                } catch (IOException e) { throw new IllegalStateException(e); }
            }
            Request request = new Request("POST", "/_bulk");
            request.addParameter("refresh", "wait_for");
            request.setEntity(new org.apache.http.entity.StringEntity(ndjson.toString(),
                    org.apache.http.entity.ContentType.create("application/x-ndjson", java.nio.charset.StandardCharsets.UTF_8)));
            if (execute(request).path("errors").asBoolean()) throw new IllegalStateException("片段索引部分失败，请重试入库");
        }
    }

    public void delete(Long documentId, Long userId) {
        if (!exists()) return;
        execute(jsonRequest("POST", "/" + indexName() + "/_delete_by_query?refresh=true",
                Map.of("query", Map.of("bool", Map.of("filter", List.of(term("documentId", documentId), term("ownerId", userId)))))));
    }

    public void deleteVersion(Long documentId, Long userId, String version) {
        if (!exists()) return;
        execute(jsonRequest("POST", "/" + indexName() + "/_delete_by_query?refresh=true",
                Map.of("query", Map.of("bool", Map.of("filter", List.of(term("documentId", documentId),
                        term("ownerId", userId), versionTerm(version)))))));
    }

    public List<Hit> lexical(String query, Long userId) {
        return searchLexical(query, List.of(term("ownerId", userId)));
    }

    /** 先限定授权文档和已发布批次，再让 ES 选候选，避免其他文档挤占名额。 */
    public List<Hit> lexical(String query, Long userId, Long documentId, String version) {
        return searchLexical(query, documentFilters(userId, documentId, version));
    }

    private List<Hit> searchLexical(String query, List<Object> filters) {
        if (!exists()) return List.of();
        Object body = Map.of("size", properties.getCandidateK(), "_source", Map.of("excludes", List.of("embedding")),
                "query", Map.of("bool", Map.of("filter", filters, "must", List.of(
                        Map.of("multi_match", Map.of("query", query, "fields", List.of("title^2", "heading^1.5", "content")))))));
        return hits(execute(jsonRequest("POST", "/" + indexName() + "/_search", body)));
    }

    public List<Hit> vector(List<Float> vector, Long userId) {
        return searchVector(vector, term("ownerId", userId));
    }

    public List<Hit> vector(List<Float> vector, Long userId, Long documentId, String version) {
        return searchVector(vector, Map.of("bool", Map.of("filter", documentFilters(userId, documentId, version))));
    }

    private static List<Object> documentFilters(Long owner, Long documentId, String version) {
        RagRetriever.requireUser(owner);
        if (documentId == null || documentId <= 0 || version == null || version.isBlank()) {
            throw new IllegalArgumentException("缺少文档编号或索引批次");
        }
        return List.of(term("ownerId", owner), term("documentId", documentId), versionTerm(version));
    }

    private List<Hit> searchVector(List<Float> vector, Object filter) {
        if (!exists()) return List.of();
        int k = properties.getCandidateK();
        Object body = Map.of("size", k, "_source", Map.of("excludes", List.of("embedding")),
                "knn", Map.of("field", "embedding", "query_vector", vector, "k", k,
                        "num_candidates", Math.max(100, k * 4), "filter", filter));
        return hits(execute(jsonRequest("POST", "/" + indexName() + "/_search", body)));
    }

    private List<Hit> hits(JsonNode response) {
        List<Hit> hits = new ArrayList<>();
        for (JsonNode hit : response.path("hits").path("hits")) {
            try { hits.add(new Hit(mapper.treeToValue(hit.path("_source"), Chunk.class), hit.path("_score").asDouble(), null)); }
            catch (IOException e) { throw new IllegalStateException("索引结构不兼容", e); }
        }
        return hits;
    }

    public synchronized void ensureIndex() {
        if (exists()) return;
        Map<String, Object> fields = new LinkedHashMap<>();
        for (String name : List.of("chunkId", "version")) fields.put(name, Map.of("type", "keyword"));
        for (String name : List.of("documentId", "ownerId")) fields.put(name, Map.of("type", "long"));
        fields.put("page", Map.of("type", "integer"));
        for (String name : List.of("title", "heading", "content")) {
            fields.put(name, Map.of("type", "text", "analyzer", properties.getAnalyzer()));
        }
        fields.put("embedding", Map.of("type", "dense_vector", "dims", properties.getEmbedding().getDimensions(),
                "index", true, "similarity", "cosine"));
        try {
            execute(jsonRequest("PUT", "/" + indexName(), Map.of("mappings", Map.of("dynamic", "strict", "properties", fields))));
        } catch (IllegalStateException e) {
            // 并发创建只容忍其他实例已经成功建立同一索引。
            if (!exists()) throw e;
        }
    }

    private boolean exists() {
        try { client().performRequest(new Request("HEAD", "/" + indexName())); return true; }
        catch (ResponseException e) {
            if (e.getResponse().getStatusLine().getStatusCode() == 404) return false;
            throw new IllegalStateException("无法检查 RAG 索引", e);
        } catch (IOException e) { throw new IllegalStateException("ES 不可用", e); }
    }
    private RestClient client() {
        RestClient client = clients.getIfAvailable();
        if (client == null) throw new IllegalStateException("RAG 需要启用 search.elasticsearch.enabled");
        return client;
    }
    private Request jsonRequest(String method, String path, Object body) {
        Request request = new Request(method, path);
        try { request.setJsonEntity(mapper.writeValueAsString(body)); return request; }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
    private JsonNode execute(Request request) {
        try {
            Response response = client().performRequest(request);
            try (var stream = response.getEntity().getContent()) { return mapper.readTree(stream); }
        } catch (IOException e) { throw new IllegalStateException("RAG Elasticsearch 操作失败", e); }
    }
    private static Object term(String field, Object value) { return Map.of("term", Map.of(field, value)); }

    /** 兼容历史动态映射 text+keyword 与新索引 keyword，两条分支均作精确匹配。 */
    static Object versionTerm(String version) {
        return Map.of("bool", Map.of("should", List.of(term("version", version), term("version.keyword", version)),
                "minimum_should_match", 1));
    }
}
