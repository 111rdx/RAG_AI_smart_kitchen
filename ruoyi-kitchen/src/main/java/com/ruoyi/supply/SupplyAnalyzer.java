package com.ruoyi.supply;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;

import static com.ruoyi.supply.SupplyTypes.*;

/** 对一个目录快照执行确定性分析。检索结果和生成文本均不参与风险、成本及影响范围计算。 */
public final class SupplyAnalyzer {
    private SupplyAnalyzer() {}

    private static final String BLOCK = "BLOCK", REVIEW = "REVIEW", OK = "OK";
    private static final Pattern CODE = Pattern.compile("[A-Z0-9_-]{1,40}");
    private static final Set<String> UNITS = Set.of("g", "ml", "pcs");
    private static final int MAX_DEPTH = 32, MAX_PATHS = 2_000;

    public static void validate(Catalog catalog) {
        new Graph(catalog);
    }

    public static Impact impact(Catalog catalog, String sourceCode) {
        Graph graph = new Graph(catalog);
        Material source = graph.materials.get(sourceCode);
        require(source != null, "请选择目录中存在的原料编码");
        return graph.trace(source);
    }

    /** 先按基础属性和风险过滤，组内按精确单位报价排序。同价时按编码稳定输出。 */
    public static List<Material> candidates(Catalog catalog, String sourceCode) {
        Graph graph = new Graph(catalog);
        Material source = graph.materials.get(sourceCode);
        require(source != null, "请选择目录中存在的原料编码");
        Usage direct = graph.usage(sourceCode);
        if (direct.maxBatch().signum() == 0) return List.of();
        record Candidate(Material material, boolean review) {}
        List<Candidate> matches = new ArrayList<>();
        for (Material target : graph.materials.values()) {
            if (source.code().equals(target.code()) || !source.category().equals(target.category())
                    || !source.unit().equals(target.unit())) continue;
            Assessment check = new Assessment();
            check.compareMaterials(source, target, direct);
            if (!BLOCK.equals(check.risk)) matches.add(new Candidate(target, REVIEW.equals(check.risk)));
        }
        Comparator<Material> byUnitCost = (a, b) ->
                a.price().multiply(b.packSize()).compareTo(b.price().multiply(a.packSize()));
        matches.sort(Comparator.comparing(Candidate::review)
                .thenComparing(Candidate::material, byUnitCost.thenComparing(Material::code)));
        return matches.stream().map(Candidate::material).toList();
    }

    public static Analysis analyze(Catalog catalog, String sourceCode, String targetCode) {
        Graph graph = new Graph(catalog);
        Material source = graph.materials.get(sourceCode), target = graph.materials.get(targetCode);
        require(source != null && target != null, "请选择目录中存在的原料编码");
        require(!sourceCode.equals(targetCode), "原料和替代品不能相同");
        Impact impact = graph.trace(source);
        Assessment check = new Assessment();
        check.compareMaterials(source, target, graph.usage(sourceCode));
        return new Analysis(source, target, check.risk, List.copyOf(check.reasons), List.copyOf(check.rows),
                impact, costChange(source, target), graph.fingerprint(source, target, impact));
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    private static void text(String value, String field) {
        require(value != null && !value.isBlank() && value.length() <= 100, field + "不能为空且限 100 字");
    }

    private static void code(String value) {
        require(value != null && CODE.matcher(value).matches(), "编码限 1 至 40 位大写字母、数字、横线或下划线");
    }

    private static void number(BigDecimal value, String field, boolean zeroAllowed) {
        require(value != null && (value.signum() > 0 || zeroAllowed && value.signum() == 0)
                && value.scale() <= 6 && (long) value.precision() - value.scale() <= 10,
                field + (zeroAllowed ? "须为非负数" : "须为正数") + "，整数最多 10 位，小数最多 6 位");
    }

    private static void validateMaterial(Material m) {
        require(m != null, "原料不能为空");
        code(m.code());
        text(m.name(), "原料名称");
        text(m.brand(), "品牌");
        text(m.supplier(), "供应商");
        text(m.category(), "原料类别");
        text(m.specVersion(), "规格版本");
        require(m.unit() != null && UNITS.contains(m.unit()), "原料单位仅支持 g、ml、pcs");
        number(m.packSize(), "每包装用量", false);
        if (m.sodium() != null) number(m.sodium(), "钠含量", true);
        if (m.price() != null) number(m.price(), "每包报价", false);
        require(m.stock() == null || m.stock() >= 0, "库存不能为负数");
        require((m.ingredients() == null || m.ingredients().length() <= 1000)
                && (m.allergens() == null || m.allergens().length() <= 1000), "配料、过敏原各限 1000 字");
    }

    private record Usage(BigDecimal maxBatch, Map<String, List<String>> recipesByOtherItem) {}

    private static final class Graph {
        final Map<String, Material> materials = new HashMap<>();
        final Map<String, Recipe> recipes = new TreeMap<>();
        final Map<String, List<Recipe>> consumers = new HashMap<>();

        Graph(Catalog catalog) {
            require(catalog != null && catalog.materials() != null && catalog.recipes() != null, "目录应包含原料和配方数组");
            require(catalog.materials().size() <= 5000 && catalog.recipes().size() <= 5000, "原料和配方分别限 5000 条");
            for (Material m : catalog.materials()) {
                validateMaterial(m);
                require(materials.put(m.code(), m) == null, "原料编码重复 " + m.code());
            }
            for (Recipe r : catalog.recipes()) {
                require(r != null, "配方不能为空");
                code(r.code());
                require(!materials.containsKey(r.code()) && recipes.put(r.code(), r) == null, "目录编码重复 " + r.code());
                text(r.name(), "配方名称");
                require("PREP".equals(r.type()) || "DISH".equals(r.type()), "配方类型应为 PREP 或 DISH");
                require(r.version() >= 1, "配方版本应从 1 开始");
                require(r.stores() != null && r.stores().size() <= 500, "门店应为数组且每道菜不超过 500 家");
                require(r.stores().isEmpty() || "DISH".equals(r.type()), "仅成品可设置门店");
                for (String store : r.stores()) text(store, "门店名称");
                require(r.items() != null && !r.items().isEmpty() && r.items().size() <= 200, "配方须包含 1 至 200 项用料");
            }
            Map<String, String> prepUnits = new HashMap<>();
            for (Recipe r : recipes.values()) {
                Set<String> seen = new HashSet<>();
                for (Item item : r.items()) {
                    require(item != null, "配方明细不能为空");
                    code(item.code());
                    require(seen.add(item.code()), "同一配方不能重复使用同一编码 " + item.code());
                    number(item.quantity(), "配方用量", false);
                    require(item.unit() != null && UNITS.contains(item.unit()), "配方单位仅支持 g、ml、pcs");
                    Material m = materials.get(item.code());
                    if (m != null) {
                        require(m.unit().equals(item.unit()), "用料与原料基础单位不一致 " + item.code());
                    } else {
                        Recipe prep = recipes.get(item.code());
                        require(prep != null && "PREP".equals(prep.type()), "配方只能引用已有原料或半成品 " + item.code());
                        String unit = prepUnits.putIfAbsent(item.code(), item.unit());
                        require(unit == null || unit.equals(item.unit()), "半成品用量单位不一致 " + item.code());
                    }
                    consumers.computeIfAbsent(item.code(), k -> new ArrayList<>()).add(r);
                }
            }
            checkDag();
        }

        // 从全部原料做拓扑排序，未被本次替代触及的孤立环路也必须拒绝。
        private void checkDag() {
            var ready = new ArrayDeque<>(materials.keySet());
            Map<String, Integer> pending = new HashMap<>(), depths = new HashMap<>();
            for (Recipe r : recipes.values()) pending.put(r.code(), r.items().size());
            int count = 0;
            while (!ready.isEmpty()) {
                String code = ready.remove();
                for (Recipe next : consumers.getOrDefault(code, List.of())) {
                    int depth = depths.merge(next.code(), depths.getOrDefault(code, 0) + 1, Integer::max);
                    require(depth <= MAX_DEPTH, "配方嵌套超过 " + MAX_DEPTH + " 层");
                    if (pending.merge(next.code(), -1, Integer::sum) == 0) {
                        ready.add(next.code());
                        count++;
                    }
                }
            }
            require(count == recipes.size(), "配方存在循环引用");
        }

        // 直接配方只扫描一次。批量筛选时每个候选可直接查询其与原料共同使用的配方。
        Usage usage(String sourceCode) {
            BigDecimal required = BigDecimal.ZERO;
            Map<String, List<String>> usedWith = new HashMap<>();
            for (Recipe r : consumers.getOrDefault(sourceCode, List.of())) {
                for (Item item : r.items()) {
                    if (item.code().equals(sourceCode)) required = required.max(item.quantity());
                    else if (materials.containsKey(item.code()))
                        usedWith.computeIfAbsent(item.code(), k -> new ArrayList<>()).add(r.code());
                }
            }
            return new Usage(required, usedWith);
        }

        Impact trace(Material source) {
            var direct = new TreeSet<String>();
            var preps = new TreeSet<String>();
            var dishes = new TreeSet<String>();
            var stores = new TreeSet<String>();
            List<Path> paths = new ArrayList<>();
            Deque<Path> queue = new ArrayDeque<>();
            queue.add(new Path(List.of(source.code()), List.of(source.name()), List.of()));
            int visits = 0, pathStores = 0;
            while (!queue.isEmpty()) {
                Path path = queue.remove();
                String current = path.codes().get(path.codes().size() - 1);
                for (Recipe r : consumers.getOrDefault(current, List.of())) {
                    pathStores += r.stores().size();
                    require(++visits <= 20_000 && pathStores <= 20_000, "影响范围过大，请拆分目录后重试");
                    if (source.code().equals(current)) direct.add(r.code());
                    if ("PREP".equals(r.type())) preps.add(r.code());
                    else dishes.add(r.code());
                    stores.addAll(r.stores());
                    var codes = new ArrayList<>(path.codes());
                    var names = new ArrayList<>(path.names());
                    codes.add(r.code());
                    names.add(r.name());
                    Path next = new Path(List.copyOf(codes), List.copyOf(names), List.copyOf(new TreeSet<>(r.stores())));
                    if (consumers.containsKey(r.code())) queue.add(next);
                    else paths.add(next);
                    // 合流的路径应全部保留。超限直接拒绝，避免把截断的清单提交审批。
                    require(paths.size() + queue.size() <= MAX_PATHS, "影响路径超过 " + MAX_PATHS + " 条，请拆分目录");
                }
            }
            return new Impact(List.copyOf(paths), List.copyOf(direct), List.copyOf(preps), List.copyOf(dishes), List.copyOf(stores));
        }

        // 收集所有受影响配方的完整依赖。路径由这些配方唯一确定，无关原料调价不影响本申请。
        String fingerprint(Material source, Material target, Impact impact) {
            Set<String> included = new TreeSet<>();
            var queue = new ArrayDeque<>(impact.intermediates());
            queue.addAll(impact.dishes());
            queue.add(source.code());
            queue.add(target.code());
            while (!queue.isEmpty()) {
                String code = queue.remove();
                if (!included.add(code)) continue;
                Recipe r = recipes.get(code);
                if (r != null) r.items().forEach(i -> queue.add(i.code()));
            }
            var hash = new Fingerprint();
            hash.add(source.code(), target.code());
            for (String code : included) {
                Material m = materials.get(code);
                if (m != null) {
                    hash.add("M", code, m.name(), m.brand(), m.supplier(), m.category(), m.specVersion(), m.unit(),
                            m.packSize(), m.sodium(), m.ingredients(), m.allergens(), m.price(), m.stock());
                } else {
                    Recipe r = recipes.get(code);
                    hash.add("R", code, r.name(), r.type(), r.version(), r.items().size(), r.stores().size());
                    r.items().stream().sorted(Comparator.comparing(Item::code))
                            .forEach(i -> hash.add(i.code(), i.quantity(), i.unit()));
                    r.stores().stream().sorted().forEach(hash::add);
                }
            }
            return HexFormat.of().formatHex(hash.digest.digest());
        }
    }

    private static final class Fingerprint {
        final MessageDigest digest;
        Fingerprint() {
            try { digest = MessageDigest.getInstance("SHA-256"); }
            catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
        }

        // 长度前缀区分空值、空串与字段内容中的分隔符。
        void add(Object... values) {
            for (Object value : values) {
                String s = value instanceof BigDecimal d ? d.stripTrailingZeros().toPlainString() : String.valueOf(value);
                String field = value == null ? "-1:" : s.length() + ":" + s;
                digest.update(field.getBytes(StandardCharsets.UTF_8));
            }
        }
    }

    private static String display(Object v) {
        if (v instanceof BigDecimal d) return d.stripTrailingZeros().toPlainString();
        return v == null || v.toString().isBlank() ? "未提供" : v.toString();
    }

    // 报价为每包价格。交叉相乘后只在最后一步舍入，避免单克价格过早截断。
    private static BigDecimal costChange(Material a, Material b) {
        if (!a.unit().equals(b.unit()) || a.price() == null || b.price() == null) return null;
        BigDecimal base = a.price().multiply(b.packSize());
        return b.price().multiply(a.packSize()).subtract(base).movePointRight(2).divide(base, 2, RoundingMode.HALF_UP);
    }

    private static final class Assessment {
        final List<Difference> rows = new ArrayList<>();
        final List<String> reasons = new ArrayList<>();
        String risk = OK;

        void flag(String level, String message) {
            if (BLOCK.equals(level) || OK.equals(risk)) risk = level;
            reasons.add(message);
        }

        void field(String label, Object before, Object after, String onChange, String reason) {
            String a = display(before), b = display(after);
            String level = a.equals(b) ? OK : onChange;
            if (missing(a) || missing(b)) {
                level = BLOCK;
                reason = label + "资料不完整，请补齐后重新分析";
            }
            if (!OK.equals(level)) flag(level, reason);
            rows.add(new Difference(label, a, b, level));
        }

        void compareMaterials(Material a, Material b, Usage direct) {
            field("品牌", a.brand(), b.brand(), OK, null);
            field("供应商", a.supplier(), b.supplier(), OK, null);
            field("原料类别", a.category(), b.category(), BLOCK, "原料类别不一致");
            field("基础单位", a.unit(), b.unit(), BLOCK, "基础单位不一致，无法等量替代");
            field("规格版本", a.specVersion(), b.specVersion(), OK, null);
            field("每包净含量", a.packSize(), b.packSize(), REVIEW, "每包净含量有变化，请复核备料及采购数量");
            field("配料", a.ingredients(), b.ingredients(), REVIEW, "配料有变化，请研发复核配方及工艺");
            Set<String> added = allergens(b.allergens());
            added.removeAll(allergens(a.allergens()));
            field("过敏原", a.allergens(), b.allergens(), added.isEmpty() ? REVIEW : BLOCK,
                    added.isEmpty() ? "过敏原声明有变化，请人工复核" : "高风险，新增过敏原 " + String.join("、", added));
            field("钠含量", a.sodium(), b.sodium(), REVIEW, "钠含量有变化，请研发复核用量");
            field("每包报价", a.price(), b.price(), OK, null);
            if (direct.maxBatch().signum() == 0) flag(BLOCK, "当前没有配方使用该原料");
            for (String code : direct.recipesByOtherItem().getOrDefault(b.code(), List.of()))
                flag(BLOCK, "配方 " + code + " 已包含该替代品，请人工复核用量");
            if (b.stock() != null && (b.stock() == 0 || a.unit().equals(b.unit())
                    && b.packSize().multiply(BigDecimal.valueOf(b.stock())).compareTo(direct.maxBatch()) < 0)) {
                flag(BLOCK, "替代品库存不足，无法满足直接配方的单批用量");
                rows.add(new Difference("库存（包）", display(a.stock()), display(b.stock()), BLOCK));
            } else {
                field("库存（包）", a.stock(), b.stock(), OK, null);
            }
        }

        static boolean missing(String value) {
            return Set.of("未提供", "未知", "不详", "待确认", "未填写", "-", "N/A").contains(value.strip());
        }

        static Set<String> allergens(String value) {
            Set<String> result = new TreeSet<>();
            if (value != null) for (String token : value.split("[、,，;；|/\\s]+")) {
                if (!token.isBlank() && !"无".equals(token)) result.add(token);
            }
            return result;
        }
    }
}
