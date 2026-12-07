package com.ruoyi.rag;

import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.mapper.RagDocumentMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static com.ruoyi.rag.RagTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagRetrieverTest {
    @Test void staleIndexContentIsExcludedBeforeRerankAndContext() {
        var config = new RagProperties();
        var embeddings = mock(RagEmbeddingService.class);
        var index = mock(RagIndexService.class);
        var reranker = mock(RagReranker.class);
        var mapper = mock(RagDocumentMapper.class);
        var parser = new DocumentParser(config);
        when(index.lexical("钙", 7L)).thenReturn(List.of(
                new Hit(new Chunk("1:0", 1L, 7L, "old", "旧文档", "", null, "不能使用"), 9, null),
                new Hit(new Chunk("2:0", 2L, 7L, "active", "当前文档", "", null, "豆腐"), 8, null)));
        RagDocument doc = new RagDocument(); doc.setId(2L); doc.setIndexVersion("active");
        when(mapper.selectList(any(com.baomidou.mybatisplus.core.conditions.Wrapper.class))).thenReturn(List.of(doc));
        var retriever = new RagRetriever(config, embeddings, index, reranker, mapper, new DocumentChunker(config), parser);
        var result = retriever.retrieve("钙", 7L, RagProperties.RetrievalMode.BM25, false);
        assertEquals(List.of("2:0"), result.hits().stream().map(h -> h.chunk().chunkId()).toList());
        assertEquals("S1", result.sources().get(0).sourceId());
        verify(index).lexical("钙", 7L); verifyNoInteractions(embeddings, reranker);
    }
}
