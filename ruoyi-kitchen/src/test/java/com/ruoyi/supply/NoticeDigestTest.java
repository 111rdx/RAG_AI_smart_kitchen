package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.rag.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruoyi.supply.TavilyMcp.*;

class NoticeDigestTest {
    final ObjectMapper json = new ObjectMapper();
    final SupplyTypes.Analysis analysis = SupplyAnalyzer.analyze(new SupplyCatalogs(json).sample(), "MAT-001", "MAT-002");
    final NoticeDigest digest = new NoticeDigest(null, null, json, "", "");
    Reference ref(String side, String path, String content) {
        return new Reference(side, "抽检通告", "https://www.samr.gov.cn/" + path, "", "", content, "www.samr.gov.cn", "UNVERIFIED_LEAD");
    }
    Search sample() {
        return new Search("REFERENCES_FOUND", List.of(
                ref("SOURCE", "a", "抽检通告\n\nQUERY SERVICE\n<!--THE END-->\n部分糕点抽检发现微生物污染问题。"),
                ref("TARGET", "a", "部分糕点抽检发现微生物污染问题。"),
                ref("SOURCE", "b", "我要看\n重置\n您尚未登录，请前往登录\n提示"),
                ref("TARGET", "c", "<p>" + analysis.target().supplier() + "生产的调味品正在召回，批次为AX-123。</p>")), List.of());
    }

    @Test void cleansAndRanksWithoutModels() throws Exception {
        var result = digest.summarize(sample(), analysis, "AX-12", "AX-123");
        assertEquals(2, result.references().size());
        assertEquals("BOTH", result.references().get(1).side());
        assertEquals("部分糕点抽检发现微生物污染问题。", result.references().get(1).excerpt());
        assertFalse(result.summary().ai());
        assertTrue(result.summary().reasons().get(0).citations().isEmpty());
        assertEquals(List.of(1), result.summary().reasons().get(1).citations());
        for (var point : result.summary().points())
            assertTrue(result.references().get(point.citation()-1).excerpt().contains(point.quote()));
        assertEquals(result, json.readValue(json.writeValueAsBytes(result), Search.class));
    }

    @Test void navigationAndPartialFailureAreNotValidConclusions() {
        var nav = List.of(sample().references().get(2));
        assertEquals("NO_RESULTS", digest.summarize(new Search("REFERENCES_FOUND", nav, List.of()), analysis, "", "").status());
        var partial = digest.summarize(new Search("UNAVAILABLE", sample().references(), List.of("超时")), analysis, "", "");
        assertTrue(partial.summary().conclusion().contains("未完成"));
        assertEquals("超时", partial.warnings().get(0));
    }

    @Test @EnabledIfSystemProperty(named = "notice.live", matches = "true")
    void publicSamples() throws Exception {
        var settings = new java.util.Properties();
        try (var in = java.nio.file.Files.newInputStream(java.nio.file.Path.of("../supply-local.properties"))) {
            settings.load(in);
        }
        var tavily = new TavilyMcp(json, settings.getProperty("SUPPLY_SAFETY_TAVILY_API_KEY"), true,
                "https://mcp.tavily.com/mcp/", Integer.parseInt(settings.getProperty("SUPPLY_SAFETY_LOCAL_PROXY_PORT", "0")));
        var config = new RagProperties();
        var local = new NoticeDigest(new RagEmbeddingService(config, json), config, json, "http://127.0.0.1:11434", "qwen3.5:2b");
        var result = local.summarize(tavily.search(List.of("调味酱 食品 抽检 通报", "调味品 食品 召回 公告")), analysis, "", "");
        assertEquals("REFERENCES_FOUND", result.status());
        assertTrue(result.summary().semantic());
        assertFalse(result.summary().points().isEmpty());
        System.out.println("Notice references=" + result.references().size() + ", selected by model=" + result.summary().ai());
        for (var point : result.summary().points())
            assertTrue(result.references().get(point.citation()-1).excerpt().contains(point.quote()));
    }

    @Test @EnabledIfSystemProperty(named = "notice.local", matches = "true")
    void localOllama() {
        var config = new RagProperties();
        var local = new NoticeDigest(new RagEmbeddingService(config, json), config, json, "http://127.0.0.1:11434", "qwen3.5:2b");
        var result = local.summarize(sample(), analysis, "", "");
        assertTrue(result.summary().semantic());
        assertTrue(result.summary().ai());
        for (var point : result.summary().points())
            assertTrue(result.references().get(point.citation()-1).excerpt().contains(point.quote()));
    }
}
