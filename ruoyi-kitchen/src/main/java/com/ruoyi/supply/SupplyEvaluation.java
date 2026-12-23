package com.ruoyi.supply;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ruoyi.supply.SupplyTypes.*;

/** 离线回归评测。按样例内去重后的标注数汇总，未提供的分母不计为 0 分或满分。 */
public final class SupplyEvaluation {
    private SupplyEvaluation() {}

    public record Case(String source, String target, List<String> expectedDishes, List<String> expectedStores,
                       String expectedRisk, List<String> expectedReasons) {}
    public record Row(String source, String target, String expectedRisk, String actualRisk, boolean candidate,
                      List<String> dishes, List<String> stores, List<String> reasons, List<String> missingDishes,
                      List<String> extraDishes, List<String> missingStores, List<String> extraStores,
                      List<String> missingReasons) {}
    public record Counts(int cases, int correctRisks, int expectedDishes, int matchedDishes,
                         int expectedStores, int matchedStores, int expectedBlocks, int falsePasses,
                         int expectedReasons, int missingReasons) {}
    public record Result(Double dishRecall, Double storeRecall, Double falsePassRate, Double reasonOmissionRate,
                         Double riskAccuracy, Counts counts, List<Row> rows) {}

    /** 依据初始 demo.json 手工标注。修改数据时应独立复核，禁止通过分析结果反推标注。 */
    public static List<Case> demoCases() {
        List<String> sauceDishes = List.of("DISH-01", "DISH-02", "DISH-03", "DISH-04");
        List<String> sauceStores = List.of("湖滨店", "西城店", "科创园店");
        return List.of(
                new Case("MAT-001", "MAT-002", sauceDishes, sauceStores, "REVIEW", List.of("钠含量有变化")),
                new Case("MAT-001", "MAT-003", sauceDishes, sauceStores, "BLOCK", List.of("新增过敏原 小麦", "配料有变化")),
                new Case("MAT-001", "MAT-004", sauceDishes, sauceStores, "OK", List.of()),
                new Case("MAT-001", "MAT-005", sauceDishes, sauceStores, "BLOCK", List.of("钠含量资料不完整")),
                new Case("MAT-006", "MAT-012", List.of("DISH-01", "DISH-02", "DISH-03"), List.of("湖滨店", "西城店"),
                        "BLOCK", List.of("类别不一致", "新增过敏原 甲壳类")),
                new Case("MAT-018", "MAT-019", List.of("DISH-03", "DISH-07", "DISH-12", "DISH-28", "DISH-29"),
                        List.of("西城店", "科创园店", "滨江店", "中心广场店", "湖滨店"), "BLOCK", List.of("已包含该替代品")),
                new Case("MAT-035", "MAT-033", List.of(), List.of(), "BLOCK", List.of("没有配方使用")),
                new Case("MAT-030", "MAT-031", List.of("DISH-13", "DISH-14", "DISH-17", "DISH-18"),
                        List.of("滨江店", "中心广场店", "湖滨店", "科创园店"), "REVIEW", List.of("钠含量有变化", "配料有变化")));
    }

    public static Result evaluate(Catalog catalog, List<Case> cases) {
        if (cases == null || cases.isEmpty() || cases.size() > 50)
            throw new IllegalArgumentException("评测需要 1 至 50 个样例");
        int correct = 0, dishes = 0, matchedDishes = 0, stores = 0, matchedStores = 0;
        int blocks = 0, passed = 0, reasons = 0, omissions = 0;
        List<Row> rows = new ArrayList<>();
        Map<String, Set<String>> candidates = new HashMap<>();
        for (Case c : cases) {
            if (c == null || c.expectedRisk() == null || !Set.of("OK", "REVIEW", "BLOCK").contains(c.expectedRisk()))
                throw new IllegalArgumentException("评测风险标注须为 OK、REVIEW 或 BLOCK");
            Set<String> dishLabels = labels(c.expectedDishes(), 2000, "菜品编码");
            Set<String> storeLabels = labels(c.expectedStores(), 20_000, "门店名称");
            Set<String> hints = c.expectedReasons() == null ? Set.of() : labels(c.expectedReasons(), 100, "提示关键词");
            Analysis actual = SupplyAnalyzer.analyze(catalog, c.source(), c.target());
            boolean candidate = candidates.computeIfAbsent(c.source(), code -> SupplyAnalyzer.candidates(catalog, code)
                    .stream().map(Material::code).collect(java.util.stream.Collectors.toSet())).contains(c.target());
            Impact impact = actual.impact();
            Set<String> foundDishes = Set.copyOf(impact.dishes()), foundStores = Set.copyOf(impact.stores());
            List<String> missingDishes = minus(dishLabels, foundDishes), missingStores = minus(storeLabels, foundStores);
            List<String> missingReasons = hints.stream()
                    .filter(hint -> actual.reasons().stream().noneMatch(reason -> reason.contains(hint))).toList();
            rows.add(new Row(c.source(), c.target(), c.expectedRisk(), actual.risk(), candidate,
                    impact.dishes(), impact.stores(), actual.reasons(), missingDishes, minus(impact.dishes(), dishLabels),
                    missingStores, minus(impact.stores(), storeLabels), missingReasons));
            if (c.expectedRisk().equals(actual.risk())) correct++;
            if ("BLOCK".equals(c.expectedRisk())) {
                blocks++;
                if (!"BLOCK".equals(actual.risk())) passed++;
            }
            dishes += dishLabels.size();
            stores += storeLabels.size();
            matchedDishes += dishLabels.size() - missingDishes.size();
            matchedStores += storeLabels.size() - missingStores.size();
            reasons += hints.size();
            omissions += missingReasons.size();
        }
        return new Result(ratio(matchedDishes, dishes), ratio(matchedStores, stores), ratio(passed, blocks),
                ratio(omissions, reasons), ratio(correct, cases.size()),
                new Counts(cases.size(), correct, dishes, matchedDishes, stores, matchedStores, blocks, passed,
                        reasons, omissions), List.copyOf(rows));
    }

    private static Set<String> labels(List<String> labels, int max, String field) {
        if (labels == null || labels.size() > max || labels.stream()
                .anyMatch(s -> s == null || s.isBlank() || s.length() > 100))
            throw new IllegalArgumentException(field + "标注应为数组，最多 " + max + " 项，每项 1 至 100 字");
        return new LinkedHashSet<>(labels);
    }

    private static List<String> minus(java.util.Collection<String> a, Set<String> b) {
        return a.stream().filter(s -> !b.contains(s)).toList();
    }

    private static Double ratio(int numerator, int denominator) {
        return denominator == 0 ? null : (double) numerator / denominator;
    }
}
