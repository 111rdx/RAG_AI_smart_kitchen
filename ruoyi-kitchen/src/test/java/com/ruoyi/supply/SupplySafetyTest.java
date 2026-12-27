package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.domain.entity.RagDocument;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupplySafetyTest {
    final SupplyEvidence evidence = mock(SupplyEvidence.class);
    final TavilyMcp external = mock(TavilyMcp.class);
    final SupplySafety service = new SupplySafety(evidence, external, new NoticeDigest(null, null, null, "", ""));
    final Catalog catalog = new SupplyCatalogs(new ObjectMapper()).sample();
    final Analysis analysis = SupplyAnalyzer.analyze(catalog, "MAT-001", "MAT-002");
    final EvidenceResult sources = new EvidenceResult(List.of(), "", List.of());

    @Test void absentEvidenceAndUnconfiguredSearchNeverBecomeSafeConclusion() {
        var review = service.review(null, analysis, sources, 7);
        assertEquals("NEEDS_REVIEW", review.status());
        assertEquals("NOT_REQUESTED", review.externalStatus());
        assertTrue(review.findings().stream().anyMatch(f -> f.code().equals("SOURCE_SPEC")));
        assertTrue(review.findings().stream().anyMatch(f -> f.code().equals("TARGET_LAB")));
        assertTrue(review.findings().stream().anyMatch(f -> f.code().equals("ADDITIVE_STANDARD")));
        verifyNoInteractions(external);
    }

    @Test void previewWithoutBatchIsReusedOnlyForSameUserAndPair() {
        when(external.search(anyList())).thenReturn(new TavilyMcp.Search("NO_RESULTS", List.of(), List.of()));
        service.preview(analysis, 7);
        var input = new SupplySafety.Options(true, "", "", "", "", null, null);
        assertEquals("NO_RESULTS", service.review(input, analysis, sources, 7).externalStatus());
        verify(external).search(argThat(q -> q.size() == 2 && q.get(0).contains(analysis.source().supplier())
                && q.get(1).contains(analysis.target().brand()) && q.stream().noneMatch(t -> t.contains("批次"))));
        service.preview(analysis, 8);
        service.preview(SupplyAnalyzer.analyze(catalog, "MAT-002", "MAT-001"), 7);
        service.review(new SupplySafety.Options(true, "LOT1", "", "", "", null, null), analysis, sources, 7);
        verify(external, times(4)).search(anyList());
        verifyNoInteractions(evidence);
    }

    @Test void publicSearchSendsOnlyCatalogIdentityAndDeclaredBatch() {
        when(external.search(anyList())).thenReturn(new TavilyMcp.Search("UNCONFIGURED", List.of(), List.of("未配置")));
        var input = new SupplySafety.Options(true, "B-001", "B-002", "调味酱", "内部商业配方机密", null, null);
        var privateSources = new EvidenceResult(List.of(new Evidence("SOURCE", "S1", 1L, "私人资料", 1,
                "PRIVATE-DOCUMENT-CONTENT", "chunk", "v1")), "", List.of());
        var review = service.review(input, analysis, privateSources, 7);
        assertEquals("UNCONFIGURED", review.externalStatus());
        verify(external).search(argThat(queries -> queries.size() == 2 && queries.get(0).contains("B-001")
                && queries.get(1).contains("B-002") && queries.stream().noneMatch(q -> q.contains("PRIVATE") || q.contains("机密"))));
    }

    @Test void reportBatchTextIsNotTreatedAsPassingTestAndVersionChangesInvalidateApproval() {
        var doc = new RagDocument();
        doc.setId(11L); doc.setTitle("检测报告"); doc.setContent("批次 B-001 检验项目 铅 检测结果 见原报告"); doc.setIndexVersion("v1");
        when(evidence.selected(11L, 7L)).thenReturn(doc);
        var input = new SupplySafety.Options(false, "B-001", "", "", "", 11L, null);
        var review = service.review(input, analysis, sources, 7);
        assertEquals("NEEDS_REVIEW", review.status());
        assertTrue(review.labs().get(0).batchMentioned());
        assertTrue(review.findings().stream().anyMatch(f -> f.code().equals("SOURCE_LAB_CHECK") && f.level().equals("REVIEW")));
        doc.setIndexVersion("v2");
        assertThrows(IllegalArgumentException.class, () -> service.verify(review, 7));
    }

    @Test void batchBoundaryAndReportOwnershipAreEnforced() {
        var doc = new RagDocument(); doc.setId(11L); doc.setTitle("报告"); doc.setContent("批次 XB-0019"); doc.setIndexVersion("v1");
        when(evidence.selected(11L, 7L)).thenReturn(doc);
        var input = new SupplySafety.Options(false, "B-001", "", "", "", 11L, null);
        assertFalse(service.review(input, analysis, sources, 7).labs().get(0).batchMentioned());
        when(evidence.selected(11L, 8L)).thenThrow(new IllegalArgumentException("无权访问"));
        assertThrows(IllegalArgumentException.class, () -> service.review(input, analysis, sources, 8));
        assertThrows(IllegalArgumentException.class, () -> service.normalize(new SupplySafety.Options(false,
                "A\nB", "", "", "", null, null)));
    }

    @Test void archivedReportsStillDeserializeWithoutNewFields() throws Exception {
        Report original = new Report(analysis, sources, null);
        var mapper = new ObjectMapper();
        var tree = mapper.valueToTree(original);
        ((com.fasterxml.jackson.databind.node.ObjectNode) tree).remove("safety");
        assertNull(mapper.treeToValue(tree, Report.class).safety());
        var request = mapper.readValue("{\"sourceCode\":\"MAT-001\",\"targetCode\":\"MAT-002\",\"generate\":false}", AnalyzeRequest.class);
        assertNull(request.safety());
    }
}
