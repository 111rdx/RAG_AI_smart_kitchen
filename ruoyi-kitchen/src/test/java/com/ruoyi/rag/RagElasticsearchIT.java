package com.ruoyi.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.utility.DockerImageName;
import java.util.*;
import static com.ruoyi.rag.RagTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@Testcontainers(disabledWithoutDocker = true)
class RagElasticsearchIT {
    @Container static final GenericContainer<?> ES = new GenericContainer<>(DockerImageName.parse(
            "docker.elastic.co/elasticsearch/elasticsearch:8.18.8"))
            .withEnv("discovery.type", "single-node").withEnv("xpack.security.enabled", "false")
            .withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m").withExposedPorts(9200)
            .waitingFor(org.testcontainers.containers.wait.strategy.Wait.forHttp("/").forStatusCode(200));

    @Test void realMappingBulkBm25KnnAndOwnership() throws Exception {
        try (RestClient rest = RestClient.builder(new HttpHost(ES.getHost(), ES.getMappedPort(9200))).build()) {
            var config = new RagProperties(); config.setAnalyzer("standard"); config.getEmbedding().setDimensions(2);
            var mapper = new ObjectMapper();
            @SuppressWarnings("unchecked") ObjectProvider<RestClient> provider = mock(ObjectProvider.class);
            when(provider.getIfAvailable()).thenReturn(rest);
            var index = new RagIndexService(provider, mapper, config, new RagEmbeddingService(config, mapper));
            index.index(List.of(new Chunk("1:0", 1L, 7L, "v1", "calcium", "", 1, "calcium tofu"),
                    new Chunk("2:0", 2L, 8L, "v1", "calcium", "", 1, "private calcium")),
                    List.of(List.of(1f, 0f), List.of(1f, 0f)));
            assertEquals(List.of("1:0"), index.lexical("calcium", 7L).stream().map(h -> h.chunk().chunkId()).toList());
            assertEquals(List.of("1:0"), index.vector(List.of(1f, 0f), 7L).stream().map(h -> h.chunk().chunkId()).toList());
            index.deleteVersion(1L, 7L, "v1");
            assertTrue(index.vector(List.of(1f, 0f), 7L).isEmpty());
            assertEquals(1, index.lexical("calcium", 8L).size());
        }
    }
}
