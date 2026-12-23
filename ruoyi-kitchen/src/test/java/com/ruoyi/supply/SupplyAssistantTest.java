package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;

class SupplyAssistantTest {
    private final Catalog catalog = new SupplyCatalogs(new ObjectMapper()).sample();

    @Test void stockoutWithNamedReplacementUsesSnapshotAndDoesNotMutate() {
        var result = SupplyAssistant.ask(catalog, "MAT-001 断供，能用 MAT-002 替代吗？有哪些门店，库存及报价？");
        assertEquals("MAT-001", result.comparison().source().code());
        assertEquals("MAT-002", result.comparison().target().code());
        assertEquals("REVIEW", result.comparison().risk());
        assertEquals(Set.of("supplier_catalog", "impact", "inventory", "purchase_quote"), Set.copyOf(result.tools()));
        assertEquals(4, result.impact().dishes().size());
        assertEquals(3, result.impact().stores().size());
        assertTrue(result.summary().contains("1200 包"));
        assertTrue(result.summary().contains("16 元"));
        assertTrue(result.summary().contains("-11.11%"));
        assertEquals(new SupplyCatalogs(new ObjectMapper()).sample(), catalog);
    }

    @Test void handlesReversedWordingAndBrandNameWithoutRelaxingRestrictions() {
        for (String q : List.of("能用 MAT-003 替换 MAT-001 吗", "C品牌复合调味酱能否代替A 品牌复合调味酱？",
                "MAT-001 能换成 C 品牌吗", "将 mat-001 替换为 mat-003")) {
            var result = SupplyAssistant.ask(catalog, q);
            assertNotNull(result.comparison(), q);
            assertEquals("MAT-001", result.comparison().source().code());
            assertEquals("MAT-003", result.comparison().target().code());
            assertEquals("BLOCK", result.comparison().risk());
            assertTrue(result.summary().contains("小麦"));
        }
    }

    @Test void ambiguousNamesCannotChooseOrCompareAnArbitraryMaterial() {
        var result = SupplyAssistant.ask(catalog, "复合调味酱断供，有什么候选？");
        assertEquals(5, result.materials().size());
        assertNull(result.impact());
        assertNull(result.comparison());
        assertEquals(List.of("supplier_catalog"), result.tools());
        assertTrue(result.summary().contains("确认"));
        var unknown = SupplyAssistant.ask(catalog, "MAT-001 断供，换成 MAT-0020");
        assertNull(unknown.comparison());
        assertTrue(unknown.summary().contains("MAT-0020"));
        assertNull(SupplyAssistant.ask(catalog, "MAT-001 和 MAT-002 可以替换吗？").comparison());
    }

    @Test void sourceAloneCanTraceImpactAndFindCandidates() {
        var result = SupplyAssistant.ask(catalog, "MAT-001（复合调味酱）停供，找替代品");
        assertEquals(List.of("MAT-001", "MAT-004", "MAT-002"), result.materials().stream().map(Material::code).toList());
        assertNotNull(result.impact());
        assertNull(result.comparison());
        assertTrue(result.tools().contains("candidate_search"));
    }

    @Test void directLookupsAreLimitedToTheRequestedData() {
        var result = SupplyAssistant.ask(catalog, "湖畔鸡腿肉库存是多少？");
        assertEquals(List.of("supplier_catalog", "inventory"), result.tools());
        assertEquals("MAT-006", result.materials().get(0).code());
        assertNull(result.impact());
        assertNull(result.comparison());
        assertThrows(IllegalArgumentException.class, () -> SupplyAssistant.ask(catalog, "   "));
        assertThrows(IllegalArgumentException.class, () -> SupplyAssistant.ask(catalog, "查".repeat(501)));
    }
}
