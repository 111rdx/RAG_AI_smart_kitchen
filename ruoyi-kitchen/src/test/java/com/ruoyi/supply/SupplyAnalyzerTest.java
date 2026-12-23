package com.ruoyi.supply;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.ruoyi.supply.SupplyAnalyzer.*;
import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;

class SupplyAnalyzerTest {
    private static BigDecimal n(String value) { return value == null ? null : new BigDecimal(value); }

    private static Material sauce(String code, String pack, String price, Integer stock) {
        return new Material(code, "调味酱", code + "牌", code + "厂", "调料", "v1", "g",
                n(pack), n("120"), "大豆、水", "大豆", n(price), stock);
    }

    private static Material alternative(String category, String unit, String sodium, String ingredients, String allergens) {
        return new Material("B", "调味酱", "B牌", "B厂", category, "v2", unit,
                n("500"), n(sodium), ingredients, allergens, n("20"), 5);
    }

    private static final Material A = sauce("A", "500", "20", 0);
    private static final Material B = sauce("B", "500", "20", 5);

    private static Item item(String code) { return new Item(code, n("30"), "g"); }
    private static Recipe prep(String code, Item... items) {
        return new Recipe(code, "腌料" + code, "PREP", 1, List.of(items), List.of());
    }
    private static Recipe dish(String code, Item... items) {
        return new Recipe(code, "菜品" + code, "DISH", 1, List.of(items), List.of("东店", "西店"));
    }
    private static Catalog catalog(Material target, Recipe... recipes) {
        return new Catalog(List.of(A, target), List.of(recipes));
    }
    private static Analysis compare(Material target) {
        return analyze(catalog(target, dish("D", item("A"))), "A", "B");
    }

    @Test void preservesConvergingAndDirectPathsButCountsEachDishAndStoreOnce() {
        var catalog = catalog(B, dish("D2", item("P3")), prep("P2", item("A")), prep("P1", item("A")),
                prep("P3", item("P1"), item("P2")), dish("D1", item("P3"), item("A")));
        Impact found = impact(catalog, "A");
        assertEquals(List.of("D1", "P1", "P2"), found.directRecipes());
        assertEquals(List.of("P1", "P2", "P3"), found.intermediates());
        assertEquals(List.of("D1", "D2"), found.dishes());
        assertEquals(List.of("东店", "西店"), found.stores());
        assertEquals(5, found.paths().size());
        assertTrue(found.paths().contains(new Path(List.of("A", "P2", "P3", "D1"),
                List.of("调味酱", "腌料P2", "腌料P3", "菜品D1"), found.stores())));
        Analysis result = analyze(catalog, "A", "B");
        assertEquals(found, result.impact());
        assertEquals("OK", result.risk());
        assertTrue(result.reasons().isEmpty());
    }

    @Test void keepsUnusedPrepAndOfflineDishButDoesNotInventStores() {
        Recipe offline = new Recipe("D", "下架菜品", "DISH", 1, List.of(item("A")), List.of());
        Impact found = impact(catalog(B, prep("P", item("A")), offline), "A");
        assertEquals(List.of("P"), found.intermediates());
        assertEquals(List.of("D"), found.dishes());
        assertEquals(2, found.paths().size());
        assertTrue(found.stores().isEmpty());
    }

    @Test void normalizesPackagePricesAndRoundsOnlyTheFinalPercentage() {
        Analysis result = compare(sauce("B", "300", "10", 1));
        assertEquals(n("-16.67"), result.costChangePercent());
        assertEquals("REVIEW", result.risk());
        assertEquals(n("0.00"), compare(sauce("B", "1000", "40", 1)).costChangePercent());
        assertEquals(n("20.00"), compare(sauce("B", "500", "24", 1)).costChangePercent());
    }

    @Test void blocksMissingEvidenceAndIncompatibleOrUnavailableStock() {
        Analysis missing = compare(alternative("调料", "g", null, " ", null));
        assertEquals("BLOCK", missing.risk());
        assertEquals(3, missing.differences().stream().filter(d -> d.level().equals("BLOCK")).count());
        assertEquals("BLOCK", compare(alternative("调料", "g", "120", "大豆、水", "未知")).risk());
        Analysis noPrice = compare(sauce("B", "500", null, null));
        assertEquals("BLOCK", noPrice.risk());
        assertNull(noPrice.costChangePercent());
        Analysis incompatible = compare(alternative("调料", "ml", "120", "大豆、水", "大豆"));
        assertEquals("BLOCK", incompatible.risk());
        assertNull(incompatible.costChangePercent());
        assertEquals("BLOCK", compare(alternative("饮品", "g", "120", "大豆、水", "大豆")).risk());
        assertEquals("BLOCK", compare(sauce("B", "500", "20", 0)).risk());
        assertEquals("BLOCK", compare(sauce("B", "10", "20", 2)).risk());
        assertEquals("REVIEW", compare(sauce("B", "10", "20", 3)).risk());
    }

    @Test void newAllergenBlocksEvenWhenOtherDifferencesOnlyRequireReview() {
        Analysis result = compare(alternative("调料", "g", "121", "大豆、水、花生", "大豆，花生"));
        assertEquals("BLOCK", result.risk());
        assertTrue(result.reasons().stream().anyMatch(reason -> reason.contains("新增过敏原 花生")));
        assertEquals("REVIEW", compare(alternative("调料", "g", "120", "水", "无")).risk());
        assertEquals("REVIEW", compare(alternative("调料", "g", "121", "大豆、水", "大豆")).risk());
    }

    @Test void refusesUnrelatedOrAlreadyCombinedSubstitutions() {
        assertEquals("BLOCK", analyze(catalog(B, dish("D", item("B"))), "A", "B").risk());
        assertEquals("BLOCK", analyze(catalog(B, prep("P", item("A"), item("B"))), "A", "B").risk());
        assertThrows(IllegalArgumentException.class, () -> analyze(catalog(B), "A", "A"));
        assertThrows(IllegalArgumentException.class, () -> analyze(catalog(B), "A", null));
        assertThrows(IllegalArgumentException.class, () -> impact(catalog(B), "MISSING"));
    }

    @Test void candidatesExcludeBlockedItemsThenRankByRiskUnitCostAndCode() {
        var catalog = new Catalog(List.of(sauce("A", "500", "20", 5),
                sauce("D", "500", "20", 10), B, sauce("C", "500", "18", 1),
                sauce("E", "250", "5", 1), sauce("F", "1000", "10", 2),
                sauce("G", "500", "1", 0), sauce("H", "500", "1", 1), sauce("I", "500", null, 2),
                new Material("J", "调味酱", "J牌", "J厂", "调料", "v2", "g",
                        n("500"), n("120"), "大豆、水、花生", "大豆、花生", n("1"), 5),
                new Material("K", "调味酱", "K牌", "K厂", "调料", "v2", "ml",
                        n("500"), n("120"), "大豆、水", "大豆", n("1"), 5),
                new Material("L", "调味酱", "L牌", "L厂", "饮品", "v2", "g",
                        n("500"), n("120"), "大豆、水", "大豆", n("1"), 5)),
                List.of(prep("P", item("A"), item("H"))));
        assertEquals(List.of("C", "B", "D", "F", "E"),
                candidates(catalog, "A").stream().map(Material::code).toList());
        assertTrue(candidates(catalog, "B").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> candidates(catalog, "MISSING"));
    }

    @Test void fingerprintIsIndependentOfOrderNumericScaleAndUnrelatedPrices() {
        var direct = prep("P", item("A"));
        var finalDish = dish("D", item("P"), item("C"));
        var other = sauce("C", "100", "9", 1);
        var spare = sauce("Z", "100", "9", 1);
        var original = new Catalog(List.of(A, B, other, spare), List.of(direct, finalDish));
        String hash = analyze(original, "A", "B").fingerprint();
        var reversed = new Recipe("D", "菜品D", "DISH", 1, List.of(item("C"), item("P")), List.of("西店", "东店"));
        var reorder = new Catalog(List.of(other, B, sauce("A", "500.0", "20.00", 0), sauce("Z", "100", "19", 1)),
                List.of(reversed, direct));
        assertEquals(hash, analyze(reorder, "A", "B").fingerprint());
        var componentChange = new Catalog(List.of(A, B, sauce("C", "100", "19", 1), spare), original.recipes());
        assertNotEquals(hash, analyze(componentChange, "A", "B").fingerprint());
        for (Recipe changed : List.of(
                new Recipe("D", "菜品D", "DISH", 2, reversed.items(), reversed.stores()),
                new Recipe("D", "菜品D", "DISH", 1, reversed.items(), List.of("东店")),
                dish("D", new Item("P", n("31"), "g"), item("C")))) {
            assertNotEquals(hash, analyze(new Catalog(original.materials(), List.of(direct, changed)), "A", "B").fingerprint());
        }
        assertNotEquals(compare(B).fingerprint(), compare(sauce("B", "500", "20", 6)).fingerprint());
    }

    @Test void rejectsCyclesEvenOutsideTheSelectedSubgraphAndRejectsBadReferences() {
        for (Catalog bad : List.of(
                catalog(B, dish("D", item("A")), prep("P", item("Q")), prep("Q", item("P"))),
                catalog(B, prep("P", item("P"))),
                catalog(B, prep("P", item("X"))),
                catalog(B, prep("P", item("D")), dish("D", item("A"))),
                catalog(B, prep("P", new Item("A", n("1"), "ml"))),
                catalog(B, prep("P", item("A")), dish("D", item("P")), dish("E", new Item("P", n("1"), "ml"))),
                catalog(B, prep("P", item("A"), item("A"))),
                catalog(B, new Recipe("P", "腌料", "PREP", 1, List.of(item("A")), List.of("门店"))))) {
            assertThrows(IllegalArgumentException.class, () -> validate(bad));
        }
    }

    @Test void rejectsMalformedCodesVersionsAndOutOfRangeNumbers() {
        assertDoesNotThrow(() -> validate(new Catalog(List.of(), List.of())));
        assertThrows(IllegalArgumentException.class, () -> validate(null));
        for (Catalog bad : List.of(catalog(A), catalog(B, prep("A", item("B"))),
                catalog(B, prep("bad", item("A"))), catalog(B, prep("P".repeat(41), item("A"))),
                catalog(B, new Recipe("D", "菜品", "DISH", 0, List.of(item("A")), List.of())),
                catalog(sauce("B", "0", "10", 1)), catalog(sauce("B", "1", "0", 1)),
                catalog(sauce("B", "1", "1", -1)), catalog(sauce("B", "1", "1.0000001", 1)),
                catalog(sauce("B", "1E+10", "1", 1)), catalog(B, prep("P", new Item("A", n("-1"), "g"))))) {
            assertThrows(IllegalArgumentException.class, () -> validate(bad));
        }
    }

    @Test void failsClosedForAnExponentialNumberOfPathsEvenWithoutDishes() {
        var recipes = new ArrayList<Recipe>();
        recipes.add(prep("P0", item("A")));
        recipes.add(prep("Q0", item("A")));
        for (int i = 1; i < 13; i++) {
            Item p = item("P" + (i - 1)), q = item("Q" + (i - 1));
            recipes.add(prep("P" + i, p, q));
            recipes.add(prep("Q" + i, p, q));
        }
        var catalog = new Catalog(List.of(A, B), recipes);
        assertThrows(IllegalArgumentException.class, () -> impact(catalog, "A"));
    }
}
