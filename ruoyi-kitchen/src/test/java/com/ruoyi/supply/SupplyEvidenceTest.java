package com.ruoyi.supply;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.mapper.RagDocumentMapper;
import com.ruoyi.rag.*;
import com.ruoyi.service.ChatModelFactory;
import com.ruoyi.service.IAiModelConfigService;
import com.sun.net.httpserver.HttpServer;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.ObjectProvider;
import reactor.core.publisher.Flux;

import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.LinkedBlockingQueue;

import static com.ruoyi.rag.RagTypes.*;
import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SuppressWarnings("unchecked")
class SupplyEvidenceTest {
    private final ObjectMapper json = new ObjectMapper();
    private final RagProperties config = new RagProperties();
    private final RagDocumentMapper docs = mock(RagDocumentMapper.class);
    private final RagIndexService index = mock(RagIndexService.class);
    private final RagEmbeddingService embedding = mock(RagEmbeddingService.class);
    private final RagReranker reranker = mock(RagReranker.class);
    private final IAiModelConfigService models = mock(IAiModelConfigService.class);
    private final ChatClient.Builder builder = mock(ChatClient.Builder.class);
    private final SupplyEvidence service = new SupplyEvidence(docs, index, config, embedding, reranker,
            new DocumentParser(config), new DocumentChunker(config), json, models, mock(ChatModelFactory.class), builder);
    private final Analysis analysis = new Analysis(material("A"), material("B"), "REVIEW", List.of(), List.of(),
            null, null, "test");

    private Material material(String code) {
        return new Material(code, "调味酱", code + "牌", "厂商", "调料", "v1", "g",
                null, null, null, null, null, null);
    }

    private RagDocument doc(long id) {
        RagDocument doc = new RagDocument();
        doc.setTitle("规格书" + id);
        doc.setId(id);
        doc.setUserId(7L);
        doc.setStatus(1);
        doc.setIndexVersion("batch" + id);
        doc.setContent("配料为大豆");
        return doc;
    }

    private Hit hit(long id, int i, long owner, String version) {
        return new Hit(new Chunk(id + ":" + i, id, owner, version, "规格书", "", i, "净含量 50 g"), 1, null);
    }

    @Test void sodiumUsesOneFocusedQueryAndPreservesScope() {
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc(1));
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
        String q = SpecField.SODIUM.query;
        when(embedding.query(q)).thenReturn(List.of(1f));
        var sodium = new Hit(new Chunk("1:2", 1L, 7L, "batch1", "规格书", "", 2,
                "每100克 钠 3200mg"), 1, null);
        when(index.lexical(q, 7L, 1L, "batch1")).thenReturn(List.of(sodium, hit(1, 3, 8, "batch1")));
        config.getRerank().setEnabled(true);
        when(reranker.rerank(eq(q), anyList())).thenThrow(new IllegalStateException());
        var result = service.lookup(material("B"), 7L, 1L, "batch1", SpecField.detect("B 的钠含量"));
        assertEquals(List.of("1:2"), result.sources().stream().map(Evidence::chunkId).toList());
        assertTrue(result.warnings().get(0).contains("重排"));
        assertFalse(q.contains("储存"));
        verify(embedding).query(q);
        verify(index).vector(List.of(1f), 7L, 1L, "batch1");
        verifyNoMoreInteractions(embedding);
    }

    @Test void decomposesBeforeFusionAndInterleavesUniqueEvidence() {
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc(1));
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
        var fields = SpecField.detect("钠、过敏原和储存");
        assertEquals(List.of(SpecField.SODIUM, SpecField.ALLERGEN, SpecField.STORAGE), fields);
        when(embedding.query(anyString())).thenReturn(List.of(1f));
        config.getRerank().setEnabled(true);
        when(reranker.rerank(anyString(), anyList())).thenAnswer(call -> call.getArgument(1));
        var shared = hit(1, 1, 7, "batch1");
        when(index.lexical(SpecField.SODIUM.query, 7L, 1L, "batch1")).thenReturn(List.of(shared, hit(1, 2, 7, "batch1")));
        when(index.lexical(SpecField.ALLERGEN.query, 7L, 1L, "batch1")).thenReturn(List.of(hit(1, 3, 7, "batch1"), shared));
        when(index.lexical(SpecField.STORAGE.query, 7L, 1L, "batch1")).thenReturn(List.of(shared));
        var result = service.lookup(material("B"), 7L, 1L, "batch1", fields);
        assertEquals(List.of("1:1", "1:3", "1:2"), result.sources().stream().map(Evidence::chunkId).toList());
        for (var field : fields) {
            verify(embedding).query(field.query);
            verify(reranker).rerank(eq(field.query), anyList());
        }
    }

    @Test void localLookupSkipsBrandOnlyCoverAndRejectsStaleVersion() throws Exception {
        var doc = doc(1);
        doc.setParsedSections(json.writeValueAsString(List.of(new Section("包装", 1, "B B牌 调味酱 v1 净含量"),
                new Section("营养成分表", 2, "每100克 钠 3200mg"), new Section("保存", 3, "冷藏"))));
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc);
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
        var fields = SpecField.detect("钠和储存条件");
        assertThrows(IllegalArgumentException.class, () -> service.lookup(material("B"), 7L, 1L, "old", fields));
        config.setMode(RagProperties.RetrievalMode.LIKE);
        var result = service.lookup(material("B"), 7L, 1L, "batch1", fields);
        assertEquals(List.of(2, 3), result.sources().stream().map(Evidence::page).toList());
        verifyNoInteractions(index, embedding, reranker);
    }

    @Test void localFourFieldsKeepFourDistinctPagesUnlessTopKIsLower() throws Exception {
        var doc = doc(1);
        doc.setParsedSections(json.writeValueAsString(List.of(new Section("包装", 1, "净含量500克"),
                new Section("营养", 2, "钠3200mg"), new Section("保存", 3, "冷藏"),
                new Section("过敏原", 4, "小麦"))));
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc);
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
        config.setMode(RagProperties.RetrievalMode.LIKE);
        var fields = SpecField.detect("过敏原、储存、钠和净含量");
        var result = service.lookup(material("B"), 7L, 1L, "batch1", fields);
        assertEquals(List.of(4, 3, 2, 1), result.sources().stream().map(Evidence::page).toList());
        config.setTopK(2);
        var limited = service.lookup(material("B"), 7L, 1L, "batch1", fields);
        assertEquals(List.of(4, 3), limited.sources().stream().map(Evidence::page).toList());
        assertTrue(limited.warnings().stream().anyMatch(w -> w.contains("上限")));
    }

    @Test void noDocumentMeansNoQueryEvenWhenGenerationRequested() {
        var result = service.collect(new AnalyzeRequest("A", "B", null, null, true), analysis, 7L);
        assertTrue(result.sources().isEmpty());
        assertTrue(result.summary().isBlank());
        assertFalse(result.warnings().isEmpty());
        verifyNoInteractions(docs, index, embedding, reranker, models, builder);
    }

    @Test void rejectsMissingOrForeignSecondDocumentBeforeAnyExternalCalls() {
        var other = doc(2);
        other.setUserId(8L);
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc(1), other, doc(1), null);
        var request = new AnalyzeRequest("A", "B", 1L, 2L, true);
        assertThrows(IllegalArgumentException.class, () -> service.collect(request, analysis, 7L));
        assertThrows(IllegalArgumentException.class, () -> service.collect(request, analysis, 7L));
        verifyNoInteractions(index, embedding, reranker, models, builder);
    }

    @Test void separateScopesBeforeFusionAndRerankWithIndependentBudgets() {
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc(1), doc(2));
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
        when(embedding.query(anyString())).thenReturn(List.of(1f));
        config.getRerank().setEnabled(true);
        when(index.lexical(startsWith("A "), eq(7L), eq(1L), eq("batch1"))).thenReturn(List.of(
                hit(1, 0, 7, "old"), hit(1, 1, 8, "batch1"), hit(3, 1, 7, "batch1"),
                hit(1, 2, 7, "batch1"), hit(1, 3, 7, "batch1"), hit(1, 4, 7, "batch1"), hit(1, 5, 7, "batch1")));
        when(index.vector(List.of(1f), 7L, 1L, "batch1")).thenReturn(List.of(hit(1, 3, 7, "batch1")));
        when(index.vector(List.of(1f), 7L, 2L, "batch2")).thenReturn(List.of(hit(2, 1, 7, "batch2")));
        when(reranker.rerank(anyString(), anyList())).thenAnswer(invocation -> invocation.getArgument(1));
        var result = service.collect(new AnalyzeRequest("A", "B", 1L, 2L, false), analysis, 7L);
        assertEquals(List.of("1:3", "1:2", "1:4", "2:1"), result.sources().stream().map(Evidence::chunkId).toList());
        assertEquals(List.of("SOURCE", "SOURCE", "SOURCE", "TARGET"), result.sources().stream().map(Evidence::side).toList());
        assertEquals(List.of("S1", "S2", "S3", "S4"), result.sources().stream().map(Evidence::ref).toList());
        verify(index).lexical(startsWith("B "), eq(7L), eq(2L), eq("batch2"));
        verify(index, never()).lexical(anyString(), anyLong());
        verify(index, never()).vector(anyList(), anyLong());
        verify(reranker).rerank(startsWith("A "), argThat(hits -> hits.size() == 4));
        verifyNoInteractions(models, builder);
    }

    @Test void preservesPageAndVersionDuringLocalFallbackAndRechecksOnSubmission() throws Exception {
        RagDocument a = doc(1);
        a.setParsedSections(json.writeValueAsString(List.of(new Section("配料", 5, "A牌调味酱 含大豆"))));
        when(docs.selectOne(any(Wrapper.class))).thenReturn(a);
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L, 0L);
        when(index.lexical(anyString(), anyLong(), anyLong(), anyString())).thenThrow(new IllegalStateException());
        var result = service.collect(new AnalyzeRequest("A", "B", 1L, null, false), analysis, 7L);
        assertEquals(5, result.sources().get(0).page());
        assertEquals("batch1", result.sources().get(0).indexVersion());
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("本地文本")));
        assertThrows(IllegalArgumentException.class, () -> service.verify(result.sources(), 7L));
    }

    @Test void draftRequiresBothCitationsAndKeepsEvidenceWhenModelFails() {
        config.setMode(RagProperties.RetrievalMode.LIKE);
        when(docs.selectOne(any(Wrapper.class))).thenReturn(doc(1), doc(2), doc(1), doc(2), doc(1), doc(2), doc(1), doc(2));
        when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
        var client = mock(ChatClient.class);
        var prompt = mock(ChatClient.ChatClientRequestSpec.class, RETURNS_SELF);
        var stream = mock(ChatClient.StreamResponseSpec.class);
        when(builder.build()).thenReturn(client);
        when(client.prompt()).thenReturn(prompt);
        when(prompt.stream()).thenReturn(stream);
        when(stream.content()).thenReturn(Flux.just("大豆[S1]和", "大豆[S2]"), Flux.just("[S1]"),
                Flux.just("[S1][S2][S3]"), Flux.error(new IllegalStateException("private upstream error")));
        var request = new AnalyzeRequest("A", "B", 1L, 2L, true);
        assertEquals("大豆[S1]和大豆[S2]", service.collect(request, analysis, 7L).summary());
        for (int attempt = 0; attempt < 3; attempt++) {
            var result = service.collect(request, analysis, 7L);
            assertTrue(result.summary().isBlank());
            assertEquals(2, result.sources().size());
            assertFalse(result.warnings().isEmpty());
            assertFalse(result.warnings().toString().contains("private"));
        }
        verify(prompt, times(4)).messages(any(Message[].class));
    }

    @Test void localDraftDisablesThinkingAndKeepsCitationCheck() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var calls = new LinkedBlockingQueue<JsonNode>();
        server.createContext("/api/chat", exchange -> {
            calls.add(json.readTree(exchange.getRequestBody()));
            String text = calls.size() == 1 ? "{\"SOURCE\":\"S1-1\",\"TARGET\":\"S2-1\"}"
                    : "{\"SOURCE\":\"S1-1\",\"TARGET\":\"S1-1\"}";
            byte[] body = json.writeValueAsBytes(Map.of("done",true,"message",Map.of("content",text)));
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try {
            org.springframework.test.util.ReflectionTestUtils.setField(service, "ollamaBase",
                    "http://127.0.0.1:" + server.getAddress().getPort());
            org.springframework.test.util.ReflectionTestUtils.setField(service, "ollamaModel", "qwen3.5:2b");
            config.setMode(RagProperties.RetrievalMode.LIKE);
            when(docs.selectOne(any(Wrapper.class))).thenReturn(doc(1), doc(2), doc(1), doc(2));
            when(docs.selectCount(any(Wrapper.class))).thenReturn(1L);
            var request = new AnalyzeRequest("A","B",1L,2L,true);
            String draft = service.collect(request,analysis,7L).summary();
            assertTrue(draft.contains("原料原文 [S1] 配料为大豆"), draft);
            assertTrue(draft.contains("候选原文 [S2] 配料为大豆"), draft);
            assertTrue(service.collect(request,analysis,7L).summary().isBlank());
            assertFalse(calls.remove().path("think").asBoolean(true));
        } finally { server.stop(0); }
    }

    @Test void elasticSearchFiltersOwnerDocumentAndBatchInsideBothQueries() throws Exception {
        var requests = new LinkedBlockingQueue<JsonNode>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            if ("HEAD".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
                return;
            }
            requests.add(json.readTree(exchange.getRequestBody()));
            byte[] body = json.writeValueAsBytes(Map.of("hits", Map.of("hits", List.of())));
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) { out.write(body); }
        });
        server.start();
        try (var rest = RestClient.builder(new HttpHost("127.0.0.1", server.getAddress().getPort())).build()) {
            ObjectProvider<RestClient> clients = mock(ObjectProvider.class);
            when(clients.getIfAvailable()).thenReturn(rest);
            when(embedding.fingerprint()).thenReturn("test");
            var es = new RagIndexService(clients, json, config, embedding);
            es.lexical("配料", 7L, 3L, "active");
            es.vector(List.of(1f), 7L, 3L, "active");
            var filters = requests.remove().at("/query/bool/filter");
            assertEquals(7, filters.at("/0/term/ownerId").asLong());
            assertEquals(3, filters.at("/1/term/documentId").asLong());
            assertEquals("active", filters.at("/2/bool/should/0/term/version").asText());
            assertEquals("active", filters.at("/2/bool/should/1/term/version.keyword").asText());
            assertEquals(filters, requests.remove().at("/knn/filter/bool/filter"));
        } finally { server.stop(0); }
    }
}
