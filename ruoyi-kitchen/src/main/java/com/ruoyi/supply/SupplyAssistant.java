package com.ruoyi.supply;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.ruoyi.supply.SupplyTypes.*;

/** 有限意图的只读查询。编码、品牌和名称由目录解析，风险及成本完全复用审批前的规则。 */
public final class SupplyAssistant {
    private SupplyAssistant() {}

    public record Answer(String summary, List<String> tools, List<Material> materials, Impact impact, Analysis comparison) {}
    private record Mention(int start, int end, List<Material> options, boolean code) {}
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Z0-9_-]+");
    private static final Pattern UNKNOWN_CODE = Pattern.compile("[A-Z]+[-_][A-Z0-9_-]+|[A-Z]+\\d+[A-Z0-9_-]*");
    private static final Pattern DISRUPTION = Pattern.compile("断供|没货|缺货|缺料|停供|停止供货|停售|下架|停产|无货");
    private static final Pattern SUBSTITUTE = Pattern.compile("替代|代替|替换|更换|换成|改用|换为|改成|候选|备选");
    private static final Pattern TRACE = Pattern.compile("影响|门店|店铺|哪些店|菜品|哪些菜|配方|半成品|涉及|追溯|用于|用到|在用");
    private static final Pattern STOCK = Pattern.compile("库存|余量|剩余|存量|有货|多少包|现货");
    private static final Pattern PRICE = Pattern.compile("价格|报价|成本|多少钱|单价|便宜|贵|采购价|进货价|差价");
    private static final int LIMIT = 20;

    // 只用于判断明确提出的需求是否已覆盖；实际操作仍由模型选择。
    static Set<String> goals(String q, boolean comparison, boolean single, List<SpecField> fields) {
        Set<String> goals = new LinkedHashSet<>();
        if (comparison) goals.add("compare");
        if (STOCK.matcher(q).find() || q.matches("(?s).*(还剩|有几包|剩几包|仓库还有).*")) goals.add("inventory");
        if (PRICE.matcher(q).find() && (!comparison || q.matches("(?s).*(报价|单价|采购价|每包).*"))) goals.add("purchase_quote");
        boolean document = SpecField.GENERAL.pattern.matcher(q).find() || q.contains("营养成分");
        boolean packOnly = !document && fields.equals(List.of(SpecField.NET_CONTENT)) && q.contains("净含量");
        if (packOnly || q.matches("(?s).*(供应商|谁供应|哪家供|供货商|谁供货|每包多重).*")) goals.add("supplier_catalog");
        if (document || (!fields.isEmpty() && !packOnly)) goals.add("specification");
        if (single && (SUBSTITUTE.matcher(q).find() || DISRUPTION.matcher(q).find() && !TRACE.matcher(q).find())) goals.add("candidate_search");
        if (!comparison && (TRACE.matcher(q).find() || single && DISRUPTION.matcher(q).find())) goals.add("impact");
        return goals;
    }

    static Resolution resolve(Catalog catalog, String question) {
        if (question == null || question.isBlank() || question.length() > 500)
            throw new IllegalArgumentException("请输入 1 至 500 字的供应链问题");
        String q = normalize(question).replace("->", "→");
        List<String> unknown = new ArrayList<>();
        var mentions = mentions(catalog, q, unknown);
        List<Material> options = mentions.stream().flatMap(m -> m.options.stream()).distinct().toList();
        if (!unknown.isEmpty()) return unresolved("目录中未找到编码 " + String.join("、", unknown) + "，请核对后重试。", options);
        if (mentions.isEmpty()) return unresolved("请提供完整原料编码、品牌或名称。", catalog.materials());
        if (mentions.stream().anyMatch(m -> m.options.size() != 1))
            return unresolved("匹配到多个原料，请用完整编码确认。", options);
        if (options.size() > 2) return unresolved("请明确一种原料，或指定原料与替代品的两个编码。", options);

        List<Material> rows = new ArrayList<>(options);
        boolean compare = options.size() == 2 && (SUBSTITUTE.matcher(q).find() || q.contains("→"));
        if (compare) {
            Mention first = mentions.get(0);
            Mention second = mentions.stream().filter(m -> !m.options.equals(first.options)).findFirst().orElseThrow();
            String between = q.substring(first.end, second.start);
            // “用 B 替代 A”与“A 断供，能用 B 替代吗”方向相反。
            if (between.matches("(?s).*(替代|代替|替换)(?!成|为|到|品|方案|候选).*")
                    && !DISRUPTION.matcher(between).find() && !between.contains("被")) {
                Collections.reverse(rows);
            } else if (!DISRUPTION.matcher(between).find()
                    && !between.matches("(?s).*(换成|换为|改用|改成|替代为|替代成|被|用|→).*")) {
                return unresolved("请确认替代方向，例如“将 " + rows.get(0).code() + " 换成 " + rows.get(1).code() + "”。", options);
            }
        }
        return new Resolution(List.copyOf(rows), compare, null);
    }

    record Resolution(List<Material> materials, boolean compare, Answer clarification) {}
    private static Resolution unresolved(String message, List<Material> options) {
        return new Resolution(List.of(), false, clarify(message, options));
    }

    public static Answer ask(Catalog catalog, String question) {
        var resolution = resolve(catalog, question);
        if (resolution.clarification() != null) return resolution.clarification();
        var options = resolution.materials();
        var tools = new ArrayList<>(List.of("supplier_catalog"));
        String q = normalize(question).replace("->", "→");
        boolean disruption = DISRUPTION.matcher(q).find(), replace = SUBSTITUTE.matcher(q).find() || q.contains("→");
        if (options.size() == 1 && disruption) replace = true;
        boolean stock = STOCK.matcher(q).find(), price = PRICE.matcher(q).find();
        boolean trace = TRACE.matcher(q).find() || replace || disruption;
        List<Material> rows = new ArrayList<>(options);
        Impact impact = null;
        Analysis comparison = null;
        StringBuilder text = new StringBuilder("按当前部门目录快照查询。");
        if (options.size() == 2 && replace) {
            comparison = SupplyAnalyzer.analyze(catalog, rows.get(0).code(), rows.get(1).code());
            impact = comparison.impact();
            text.append(rows.get(0).code()).append(" 换成 ").append(rows.get(1).code()).append("，");
            text.append(switch (comparison.risk()) {
                case "BLOCK" -> "存在阻断项，不能提交替代申请。";
                case "REVIEW" -> "存在差异，需采购和研发审核。";
                default -> "未发现规则阻断项，仍需审批。";
            });
            if (!comparison.reasons().isEmpty()) text.append(String.join("。", comparison.reasons())).append("。");
            if (comparison.costChangePercent() != null)
                text.append("单位成本变动 ").append(comparison.costChangePercent().toPlainString()).append("%。");
            stock = price = true;
        } else if (options.size() == 1) {
            Material source = options.get(0);
            if (trace) impact = SupplyAnalyzer.impact(catalog, source.code());
            if (replace) {
                tools.add("candidate_search");
                var candidates = SupplyAnalyzer.candidates(catalog, source.code());
                rows.addAll(candidates.stream().limit(LIMIT).toList());
                text.append("找到 ").append(candidates.size()).append(" 项无规则阻断的候选，仍需人工审核。");
                if (candidates.size() > LIMIT) text.append("仅展示前 ").append(LIMIT).append(" 项。");
            }
        } else if (trace) {
            return clarify("请指定需要追踪影响的原料编码。", options);
        }
        if (impact != null) {
            tools.add("impact");
            text.append("涉及 ").append(impact.dishes().size()).append(" 道菜、").append(impact.stores().size()).append(" 家门店。");
            if (!impact.stores().isEmpty()) text.append(String.join("、", impact.stores().stream().limit(10).toList()))
                    .append(impact.stores().size() > 10 ? "等。" : "。");
        }
        if (stock) tools.add("inventory");
        if (price) tools.add("purchase_quote");
        for (Material m : rows.stream().limit(5).toList()) {
            text.append(m.code()).append(" ").append(m.brand()).append(" ").append(m.name());
            if (stock) text.append("，库存").append(m.stock() == null ? "待核实" : m.stock() + " 包");
            if (price) text.append("，每包报价").append(m.price() == null ? "待核实" : m.price().toPlainString() + " 元");
            text.append("。");
        }
        return new Answer(text.toString(), List.copyOf(tools), List.copyOf(rows), impact, comparison);
    }

    private static Answer clarify(String text, List<Material> options) {
        if (options.size() > LIMIT) text += "先列出前 " + LIMIT + " 项。";
        return new Answer(text, List.of("supplier_catalog"), options.stream().limit(LIMIT).toList(), null, null);
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toUpperCase(Locale.ROOT).strip().replaceAll("\\s+", " ");
    }

    private static List<Mention> mentions(Catalog catalog, String q, List<String> unknown) {
        Map<String, Material> byCode = catalog.materials().stream().collect(Collectors.toMap(Material::code, m -> m));
        Map<String, Set<Material>> names = new HashMap<>();
        for (var m : catalog.materials()) {
            String brand = normalize(m.brand()), name = normalize(m.name());
            for (String term : List.of(brand, name, brand + name, brand + " " + name)) {
                names.computeIfAbsent(term, k -> new LinkedHashSet<>()).add(m);
                names.computeIfAbsent(term.replace(" ", ""), k -> new LinkedHashSet<>()).add(m);
            }
        }
        List<Mention> refs = new ArrayList<>();
        var codes = IDENTIFIER.matcher(q);
        while (codes.find()) {
            String id = codes.group();
            if (byCode.containsKey(id)) refs.add(new Mention(codes.start(), codes.end(), List.of(byCode.get(id)), true));
            else if (UNKNOWN_CODE.matcher(id).matches() && !names.containsKey(id)) unknown.add(id);
        }
        // 同一位置的更长名称优先，例如“黑胡椒”优先于“胡椒”。编码与相邻名称指向同一项时合并。
        for (var entry : names.entrySet()) {
            String term = entry.getKey();
            if (term.isBlank() || !q.contains(term)) continue;
            List<Material> options = List.copyOf(entry.getValue());
            for (int i = q.indexOf(term); i >= 0; i = q.indexOf(term, i + term.length())) {
                int end = i + term.length();
                if (i > 0 && latin(q.charAt(i - 1)) && latin(term.charAt(0))
                        || end < q.length() && latin(q.charAt(end)) && latin(term.charAt(term.length() - 1))) continue;
                refs.add(new Mention(i, end, options, false));
            }
        }
        refs.sort(Comparator.comparingInt(Mention::start).thenComparing(Mention::code, Comparator.reverseOrder())
                .thenComparing(Comparator.comparingInt(Mention::end).reversed()));
        List<Mention> result = new ArrayList<>();
        for (var next : refs) {
            if (!result.isEmpty()) {
                Mention last = result.get(result.size() - 1);
                if (next.start < last.end) continue;
                if (q.substring(last.end, next.start).matches("[ ()的]*")) {
                    var common = last.options.stream().filter(next.options::contains).toList();
                    if (!common.isEmpty()) {
                        result.set(result.size() - 1, new Mention(last.start, next.end, common, last.code || next.code));
                        continue;
                    }
                }
            }
            result.add(next);
        }
        return result;
    }

    private static boolean latin(char c) {
        return c <= 127 && Character.isLetterOrDigit(c);
    }
}
