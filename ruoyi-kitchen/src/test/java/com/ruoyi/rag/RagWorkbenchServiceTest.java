package com.ruoyi.rag;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.domain.entity.RagDocument;
import com.ruoyi.mapper.RagDocumentMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RagWorkbenchServiceTest {
    private final RagDocumentMapper documents = mock(RagDocumentMapper.class);
    private final RagIndexService index = mock(RagIndexService.class);
    private final RagProperties config = new RagProperties();
    private final RagWorkbenchService service = new RagWorkbenchService(documents, index, config);
    @BeforeAll static void metadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "workbench-test"), RagDocument.class);
    }
    private RagDocument document(int status, String version) {
        var doc = new RagDocument(); doc.setId(7L); doc.setUserId(2L); doc.setStatus(status); doc.setIndexVersion(version); doc.setTitle("资料"); doc.setContent("A😀文"); return doc;
    }
    @Test void documentLookupEnforcesOwnerAndDoesNotQueryIndexForMissingDocument() {
        when(documents.selectOne(any(Wrapper.class))).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> service.document(7L, 2L));
        var captured = ArgumentCaptor.forClass(Wrapper.class);
        verify(documents).selectOne(captured.capture());
        var query = (com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<?>) captured.getValue();
        assertTrue(query.getSqlSegment().contains("user_id"));
        assertTrue(query.getParamNameValuePairs().containsValue(2L));
        assertTrue(query.getParamNameValuePairs().containsValue(7L));
        verifyNoInteractions(index);
    }
    @Test void unpublishedDocumentDoesNotClaimToHaveIndexedChunks() {
        when(documents.selectOne(any(Wrapper.class))).thenReturn(document(0, null));
        var result = service.document(7L, 2L);
        assertTrue(result.chunks().isEmpty()); assertEquals(3, result.parsedCharacters());
        verify(index, never()).documentChunks(any(), any(), any());
    }
    @Test void publishedDocumentUsesExactOwnerAndPublishedVersion() {
        when(documents.selectOne(any(Wrapper.class))).thenReturn(document(1, "published"));
        when(index.documentChunks(7L, 2L, "published")).thenReturn(List.of());
        assertEquals("published", service.document(7L, 2L).version());
        verify(index).documentChunks(7L, 2L, "published");
    }
    @Test void configDoesNotExposeCredentialsOrEndpointAddresses() throws Exception {
        config.getEmbedding().setApiKey("secret-embedding-key"); config.getRerank().setApiKey("secret-rerank-key");
        var json = new ObjectMapper().writeValueAsString(service.config(2L));
        assertFalse(json.contains("secret")); assertFalse(json.contains("http")); assertFalse(json.contains("apiKey"));
        assertTrue(json.contains("dimensions"));
    }
    @Test void corpusFingerprintChangesAfterPublicationVersionChanges() {
        when(documents.selectList(any(Wrapper.class))).thenReturn(List.of(document(1, "v1")), List.of(document(1, "v2")));
        var before = service.corpus(2L); var after = service.corpus(2L);
        assertEquals(1, before.publishedDocuments()); assertNotEquals(before.fingerprint(), after.fingerprint());
    }
    @Test void unauthenticatedCallsNeverReadUserData() {
        assertThrows(IllegalArgumentException.class, () -> service.document(7L, null));
        assertThrows(IllegalArgumentException.class, () -> service.config(0L));
        assertThrows(IllegalArgumentException.class, () -> service.corpus(null));
        verifyNoInteractions(documents, index);
    }
}
