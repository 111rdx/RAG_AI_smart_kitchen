package com.ruoyi.rag;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.rag.RagTypes.*;

class RagAlgorithmsTest {
    private Hit hit(String id) { return new Hit(new Chunk(id, 1L, 7L, "v", "t", "h", null, "正文"), 1, null); }

    @Test void rrfRewardsAgreementAndDeduplicatesEachRanking() {
        var result = RankFusion.rrf(List.of(List.of(hit("a"), hit("b"), hit("b")), List.of(hit("b"), hit("c"))), 60);
        assertEquals("b", result.get(0).chunk().chunkId());
        assertEquals(3, result.size());
        assertEquals(1.0 / 62 + 1.0 / 61, result.get(0).score(), 1e-12);
    }

    @Test void unicodeChunkingPreservesAllContentAndTerminates() {
        var config = new RagProperties(); config.setChunkSize(64); config.setChunkOverlap(10);
        config.setSplitMode(RagProperties.SplitMode.FIXED);
        String content = "钙😀蛋白质".repeat(70);
        var chunks = new DocumentChunker(config).split(1L, 7L, "v", "标题", List.of(new Section("章节", 2, content)));
        assertTrue(chunks.size() > 1);
        StringBuilder restored = new StringBuilder(chunks.get(0).content());
        for (int i = 1; i < chunks.size(); i++) {
            String value = chunks.get(i).content();
            restored.append(value.substring(value.offsetByCodePoints(0, 10)));
        }
        assertEquals(content, restored.toString());
        assertTrue(chunks.stream().allMatch(c -> c.content().codePointCount(0, c.content().length()) <= 64));
        assertEquals(2, chunks.get(0).page());
    }

    @Test void chunkerRejectsInvalidOverlapAndTooManyChunks() {
        var config = new RagProperties(); config.setChunkSize(64); config.setChunkOverlap(64);
        var chunker = new DocumentChunker(config);
        assertThrows(IllegalArgumentException.class, () -> chunker.split(1L, 1L, "v", "t", List.of(new Section("", null, "文字"))));
        config.setChunkOverlap(0); config.setMaxChunks(1);
        assertThrows(IllegalArgumentException.class, () -> chunker.split(1L, 1L, "v", "t", List.of(new Section("", null, "字".repeat(150)))));
    }

    @Test void markdownKeepsHeadingAndDoesNotSplitAcrossSections() {
        var config = new RagProperties();
        var sections = new DocumentParser(config).text("# 钙\n豆腐\n# 蛋白质\n鸡蛋");
        assertEquals(2, sections.size());
        assertEquals("钙", sections.get(0).heading());
        assertEquals("蛋白质", sections.get(1).heading());
    }

    @Test void parserRejectsMalformedUtf8AndUnsupportedFormat() {
        var parser = new DocumentParser(new RagProperties());
        assertThrows(IllegalArgumentException.class, () -> parser.parse(new MockMultipartFile("file", "a.txt", "text/plain", new byte[]{(byte)0xff})));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(new MockMultipartFile("file", "a.exe", "text/plain", "abc".getBytes(StandardCharsets.UTF_8))));
    }

    @Test void blankPdfCoverDoesNotDiscardLaterText() throws Exception {
        byte[] bytes;
        try (var pdf = new org.apache.pdfbox.pdmodel.PDDocument(); var output = new java.io.ByteArrayOutputStream()) {
            pdf.addPage(new org.apache.pdfbox.pdmodel.PDPage());
            var second = new org.apache.pdfbox.pdmodel.PDPage(); pdf.addPage(second);
            try (var stream = new org.apache.pdfbox.pdmodel.PDPageContentStream(pdf, second)) {
                stream.beginText(); stream.setFont(org.apache.pdfbox.pdmodel.font.PDType1Font.HELVETICA, 12);
                stream.newLineAtOffset(50, 700); stream.showText("calcium evidence"); stream.endText();
            }
            pdf.save(output); bytes = output.toByteArray();
        }
        var sections = new DocumentParser(new RagProperties()).parse(new MockMultipartFile("file", "sample.pdf", "application/pdf", bytes));
        assertEquals(2, sections.size());
        assertTrue(sections.get(1).text().contains("calcium evidence"));
        assertEquals(2, sections.get(1).page());
    }

    @Test void citationGuardRejectsInventedAndMissingReferences() {
        var sources = List.of(new Source("S1", "1:0", 1L, "t", "", null, "豆腐"));
        assertTrue(CitationGuard.valid("豆腐 [S1]", sources));
        assertFalse(CitationGuard.valid("豆腐 [S1][S9]", sources));
        assertFalse(CitationGuard.valid("没有引用", sources));
        assertFalse(CitationGuard.valid(null, sources));
    }

    @Test void metricsHaveKnownValuesAndDoNotCountDuplicatesTwice() {
        var row = RagEvaluator.metrics("q", "HYBRID", List.of("x", "a", "a"), Set.of("a", "b"), false, 1);
        assertEquals(1.0, row.hitAtK()); assertEquals(0.5, row.recallAtK()); assertEquals(0.5, row.reciprocalRank());
        assertEquals((1 / (Math.log(3) / Math.log(2))) / (1 + 1 / (Math.log(3) / Math.log(2))), row.ndcgAtK(), 1e-10);
        var noAnswer = RagEvaluator.metrics("q", "BM25", List.of("a"), Set.of(), false, 1);
        assertNull(noAnswer.recallAtK()); assertNull(noAnswer.hitAtK());
    }

    @Test void fingerprintChangesOnEmbeddingAndChunkingChangesButNotSecret() {
        var config = new RagProperties();
        var service = new RagEmbeddingService(config, new com.fasterxml.jackson.databind.ObjectMapper());
        String first = service.fingerprint();
        config.getEmbedding().setApiKey("secret"); assertEquals(first, service.fingerprint());
        config.getEmbedding().setRevision("v2"); assertNotEquals(first, service.fingerprint());
        String second = service.fingerprint(); config.setChunkSize(600); assertNotEquals(second, service.fingerprint());
    }

    @Test void anonymousUsersCannotAccessKnowledge() {
        assertThrows(IllegalArgumentException.class, () -> RagRetriever.requireUser(null));
        assertThrows(IllegalArgumentException.class, () -> RagRetriever.requireUser(-1L));
        assertDoesNotThrow(() -> RagRetriever.requireUser(7L));
    }
}
