package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static com.ruoyi.supply.SupplyEvaluation.*;
import static com.ruoyi.supply.SupplyTypes.Catalog;
import static org.junit.jupiter.api.Assertions.*;

class SupplyEvaluationTest {
    private static Catalog demo;

    @BeforeAll static void loadCatalog() throws IOException {
        try (var in = SupplyEvaluationTest.class.getResourceAsStream("/supply/demo.json")) {
            assertNotNull(in);
            demo = new ObjectMapper().readValue(in, Catalog.class);
        }
    }

    @Test void fixedDemoLabelsCoverDirectIndirectBlockedAndUnusedMaterials() {
        var result = evaluate(demo, demoCases());
        assertEquals(new Counts(8, 8, 28, 28, 23, 23, 5, 0, 10, 0), result.counts());
        assertEquals(1.0, result.dishRecall());
        assertEquals(1.0, result.storeRecall());
        assertEquals(1.0, result.riskAccuracy());
        assertEquals(0.0, result.falsePassRate());
        assertEquals(0.0, result.reasonOmissionRate());
        for (Row row : result.rows()) {
            assertEquals(!"BLOCK".equals(row.expectedRisk()), row.candidate());
            assertTrue(row.extraDishes().isEmpty() && row.extraStores().isEmpty());
        }
    }

    @Test void computesMicroAveragesWithDeduplicatedAnnotationsAndShowsErrors() {
        var altered = new Case("MAT-001", "MAT-002", List.of("DISH-01", "DISH-01", "DISH-99"),
                List.of("未覆盖店", "未覆盖店"), "BLOCK", List.of("钠含量", "遗漏提示", "遗漏提示"));
        var result = evaluate(demo, List.of(altered, demoCases().get(1)));
        assertEquals(new Counts(2, 1, 6, 5, 4, 3, 2, 1, 4, 1), result.counts());
        assertEquals(5.0 / 6, result.dishRecall());
        assertEquals(0.75, result.storeRecall());
        assertEquals(0.5, result.falsePassRate());
        assertEquals(0.25, result.reasonOmissionRate());
        assertEquals(0.5, result.riskAccuracy());
        Row row = result.rows().get(0);
        assertTrue(row.candidate());
        assertEquals("REVIEW", row.actualRisk());
        assertEquals(List.of("DISH-99"), row.missingDishes());
        assertEquals(List.of("DISH-02", "DISH-03", "DISH-04"), row.extraDishes());
        assertEquals(List.of("未覆盖店"), row.missingStores());
        assertEquals(List.of("遗漏提示"), row.missingReasons());
    }

    @Test void leavesRatesUndefinedWithoutRelevantAnnotations() {
        var result = evaluate(demo, List.of(new Case("MAT-001", "MAT-004", List.of(), List.of(), "OK", null)));
        assertNull(result.dishRecall());
        assertNull(result.storeRecall());
        assertNull(result.falsePassRate());
        assertNull(result.reasonOmissionRate());
        assertEquals(1.0, result.riskAccuracy());
    }

    @Test void rejectsInvalidInputsInsteadOfSilentlyDroppingCases() {
        assertThrows(IllegalArgumentException.class, () -> evaluate(demo, List.of()));
        for (var c : List.of(
                new Case("MAT-001", "MAT-002", null, List.of(), "OK", null),
                new Case("MAT-001", "MAT-002", List.of(), List.of(), "PASS", null),
                new Case("MAT-001", "MAT-002", List.of(), List.of(), "OK", List.of(" ")),
                new Case("MAT-001", "MAT-999", List.of(), List.of(), "BLOCK", null))) {
            assertThrows(IllegalArgumentException.class, () -> evaluate(demo, List.of(c)));
        }
    }
}
