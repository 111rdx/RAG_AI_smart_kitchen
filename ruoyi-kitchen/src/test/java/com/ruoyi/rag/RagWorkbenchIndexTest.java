package com.ruoyi.rag;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.rag.RagTypes.*;

class RagWorkbenchIndexTest {
    @Test void previewReadsStoredVectorsWithOwnerDocumentVersionFiltersAndNumericOrder() throws Exception {
        var mapper = new ObjectMapper(); var received = new AtomicReference<JsonNode>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            if ("HEAD".equals(exchange.getRequestMethod())) { exchange.sendResponseHeaders(200, -1); exchange.close(); return; }
            received.set(mapper.readTree(exchange.getRequestBody()));
            var hits = new ArrayList<Object>();
            for (int number : List.of(10, 2)) {
                var chunk = new Chunk("7:" + number, 7L, 2L, "published", "title", "heading", 1, "actual text");
                var source = (com.fasterxml.jackson.databind.node.ObjectNode) mapper.valueToTree(chunk);
                source.set("embedding", mapper.valueToTree(List.of(0.1f, 0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1f)));
                hits.add(Map.of("_source", source));
            }
            byte[] body = mapper.writeValueAsBytes(Map.of("hits", Map.of("hits", hits)));
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try (var client = RestClient.builder(new HttpHost("127.0.0.1", server.getAddress().getPort(), "http")).build()) {
            ObjectProvider<RestClient> clients = mock(ObjectProvider.class); when(clients.getIfAvailable()).thenReturn(client);
            var embeddings = mock(RagEmbeddingService.class); when(embeddings.fingerprint()).thenReturn("test");
            var index = new RagIndexService(clients, mapper, new RagProperties(), embeddings);
            var preview = index.documentChunks(7L, 2L, "published");
            assertEquals(List.of("7:2", "7:10"), preview.stream().map(item -> item.chunk().chunkId()).toList());
            assertEquals(10, preview.get(0).dimensions()); assertEquals(8, preview.get(0).vectorPreview().size());
            assertEquals(0.1f, preview.get(0).vectorPreview().get(0));
            var filters = received.get().path("query").path("bool").path("filter");
            assertEquals(7L, filters.get(0).path("term").path("documentId").asLong());
            assertEquals(2L, filters.get(1).path("term").path("ownerId").asLong());
            var version = filters.get(2).path("bool");
            assertEquals(1, version.path("minimum_should_match").asInt());
            assertEquals("published", version.path("should").get(0).path("term").path("version").asText());
            assertEquals("published", version.path("should").get(1).path("term").path("version.keyword").asText());
        } finally { server.stop(0); }
    }
}
