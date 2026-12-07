package com.ruoyi.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.service.*;
import com.ruoyi.service.impl.RagServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.ruoyi.rag.RagTypes.*;

class RagGenerationTest {
    @Test void missingEvidenceAbstainsWithoutCallingGenerationModel() {
        var config = new RagProperties();
        var retriever = mock(RagRetriever.class);
        var builder = mock(ChatClient.Builder.class);
        var models = mock(IAiModelConfigService.class);
        var factory = mock(ChatModelFactory.class);
        when(retriever.retrieve("未知", 7L, RagProperties.RetrievalMode.HYBRID, false)).thenReturn(
                new Retrieval(List.of(), List.of(), "HYBRID", false, "index", "model", Map.of()));
        var service = new RagServiceImpl(builder, models, factory, config, new DocumentParser(config), new DocumentChunker(config),
                mock(RagEmbeddingService.class), mock(RagIndexService.class), retriever, new ObjectMapper());
        var result = service.answer("未知", 7L);
        assertTrue(result.abstained()); assertEquals(RagServiceImpl.NO_EVIDENCE, result.answer());
        var events = service.events("未知", 7L).collectList().block();
        assertEquals(List.of("sources", "delta", "done"), events.stream().map(Event::type).toList());
        verifyNoInteractions(builder, models, factory);
    }
}
