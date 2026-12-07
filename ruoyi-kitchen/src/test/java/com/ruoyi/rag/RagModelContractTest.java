package com.ruoyi.rag;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static com.ruoyi.rag.RagTypes.*;
import static org.junit.jupiter.api.Assertions.*;

class RagModelContractTest {
    private HttpServer server;
    private final ObjectMapper mapper = new ObjectMapper();
    private final AtomicReference<JsonNode> received = new AtomicReference<>();
    private final AtomicReference<String> response = new AtomicReference<>();
    private RagProperties config;
    @BeforeEach void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            received.set(mapper.readTree(exchange.getRequestBody()));
            byte[] bytes = response.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (var out = exchange.getResponseBody()) { out.write(bytes); }
        });
        server.start(); config = new RagProperties();
        config.getEmbedding().setDimensions(2);
        config.getEmbedding().setUrl(url());
    }
    @AfterEach void stop() { server.stop(0); }
    private String url() { return "http://127.0.0.1:" + server.getAddress().getPort() + "/"; }

    @Test void ollamaDisablesTruncationAndUsesQueryPrefix() {
        response.set("{\"embeddings\":[[1,0]]}");
        config.getEmbedding().setQueryPrefix("query: ");
        assertEquals(List.of(1f, 0f), new RagEmbeddingService(config, mapper).query("钙"));
        assertEquals("query: 钙", received.get().path("input").get(0).asText());
        assertFalse(received.get().path("truncate").asBoolean());
    }
    @Test void openAiReordersBatchByResponseIndex() {
        config.getEmbedding().setProvider("openai");
        response.set("{\"data\":[{\"index\":1,\"embedding\":[0,1]},{\"index\":0,\"embedding\":[1,0]}]}");
        assertEquals(List.of(List.of(1f, 0f), List.of(0f, 1f)),
                new RagEmbeddingService(config, mapper).embed(List.of("a", "b"), false));
    }
    @Test void rejectsWrongDimensionAndZeroVectors() {
        response.set("{\"embeddings\":[[1,0,0]]}");
        var service = new RagEmbeddingService(config, mapper);
        assertThrows(IllegalStateException.class, () -> service.query("x"));
        response.set("{\"embeddings\":[[0,0]]}");
        assertThrows(IllegalStateException.class, () -> service.query("x"));
    }
    @Test void rerankUsesReturnedIndicesAndRejectsDuplicates() {
        config.getRerank().setEnabled(true); config.getRerank().setModel("test"); config.getRerank().setUrl(url());
        var hits = List.of(new Hit(new Chunk("a", 1L, 1L, "v", "t", "", null, "a"), 1, null),
                new Hit(new Chunk("b", 1L, 1L, "v", "t", "", null, "b"), 1, null));
        var reranker = new RagReranker(config, mapper);
        response.set("{\"results\":[{\"index\":1,\"relevance_score\":0.9},{\"index\":0,\"relevance_score\":0.1}]}");
        assertEquals("b", reranker.rerank("q", hits).get(0).chunk().chunkId());
        response.set("{\"results\":[{\"index\":0,\"relevance_score\":0.9},{\"index\":0,\"relevance_score\":0.1}]}");
        assertThrows(IllegalStateException.class, () -> reranker.rerank("q", hits));
    }
}
