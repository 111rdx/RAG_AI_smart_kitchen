package com.ruoyi.supply;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import static com.ruoyi.supply.SupplyTypes.*;

/** 每次问题独享一个有界的只读执行上下文。模型选择操作，事实和审核结论由业务代码输出。 */
@Service
public class SupplyAgent {
    private static final int LIMIT = 8;
    private final SupplyStore store;
    private final SupplyBindings bindings;
    private final SupplyEvidence evidence;
    private final SupplyPlanner planner;
    private final ObjectMapper json;
    private final int timeout;
    private final ExecutorService pool = new ThreadPoolExecutor(0, 4, 30, TimeUnit.SECONDS,
            new SynchronousQueue<>(), new ThreadPoolExecutor.AbortPolicy());

    public SupplyAgent(SupplyStore store, SupplyBindings bindings, SupplyEvidence evidence, SupplyPlanner planner,
                       ObjectMapper json, @Value("${supply.agent.timeout-seconds:90}") int seconds) {
        this.store = store;
        this.bindings = bindings;
        this.evidence = evidence;
        this.planner = planner;
        this.json = json;
        this.timeout = Math.min(120, Math.max(1, seconds));
    }

    @PreDestroy void stop() { pool.shutdownNow(); }

    public record Step(String name, String code, String target, String origin, boolean ok, String result, long ms) {}
    public record Result(String status, long revision, SupplyAssistant.Answer answer, List<Step> steps,
                         List<Evidence> sources, List<String> warnings, long elapsedMs, int inputTokens, int outputTokens) {}

    public Result ask(SupplyActor user, String question) {
        return ask(user, question, planner);
    }

    Result ask(SupplyActor user, String question, SupplyPlanner selected) {
        long start = System.nanoTime();
        var snapshot = store.load(user.deptId(), false);
        var resolved = SupplyAssistant.resolve(snapshot.catalog(), question);
        if (resolved.clarification() != null) return new Result("CLARIFY", snapshot.revision(), resolved.clarification(),
                List.of(), List.of(), List.of(), elapsed(start), 0, 0);
        var run = new Run(user, snapshot, resolved, start);
        Future<Result> task;
        try {
            task = pool.submit(() -> run.execute(question, selected));
        } catch (RejectedExecutionException busy) {
            throw new IllegalArgumentException("Agent 正忙，请稍后重试或使用规则查询");
        }
        try {
            return task.get(timeout, TimeUnit.SECONDS);
        } catch (ExecutionException failure) {
            if (failure.getCause() instanceof IllegalArgumentException stale) throw stale;
            throw new IllegalArgumentException("Agent 未完成，请检查模型与资料服务或改用规则查询");
        } catch (InterruptedException | TimeoutException interrupted) {
            task.cancel(true);
            if (interrupted instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalArgumentException("Agent 已超时或中断，未生成结论");
        }
    }

    private static long elapsed(long start) { return (System.nanoTime() - start) / 1_000_000; }

    private record Action(String name, Material material, String target) {
        String key() { return name + " " + material.code() + (target == null ? "" : " " + target); }
    }

    private final class Run {
        final SupplyActor user;
        final SupplyStore.Snapshot snapshot;
        final long start;
        final Map<String,Action> allowed = new LinkedHashMap<>();
        final List<Step> steps = new ArrayList<>();
        final List<Material> rows;
        final List<Evidence> sources = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();
        final Set<String> required = new LinkedHashSet<>();
        final Material source;
        List<SpecField> fields = List.of();
        Impact impact;
        Analysis comparison;
        int input, output;

        Run(SupplyActor user, SupplyStore.Snapshot snapshot, SupplyAssistant.Resolution resolved, long start) {
            this.user = user;
            this.snapshot = snapshot;
            this.start = start;
            rows = new ArrayList<>(resolved.materials());
            source = rows.get(0);
            if (resolved.compare()) {
                require(new Action("compare", source, rows.get(1).code()));
                for (var m : rows) require(new Action("specification", m, null));
            }
            for (var m : rows) {
                for (String name : List.of("inventory","purchase_quote","supplier_catalog","specification"))
                    add(new Action(name, m, null));
            }
            add(new Action("impact", source, null));
            if (rows.size() == 1) add(new Action("candidate_search", source, null));
        }

        void add(Action a) { allowed.put(a.key(), a); }
        void require(Action a) { add(a); required.add(a.key()); }

        Result execute(String question, SupplyPlanner selected) {
            String status = "DONE";
            boolean comparisonRequest = !required.isEmpty();
            if (!comparisonRequest) fields = SpecField.detect(question);
            var goals = SupplyAssistant.goals(question, comparisonRequest, rows.size() == 1, fields);
            if (rows.size() == 2 && required.isEmpty()) {
                if (goals.contains("impact")) throw new IllegalArgumentException("请一次追踪一种原料的影响范围");
                for (String name : List.copyOf(goals)) {
                    goals.remove(name);
                    for (Material m : rows) goals.add(name + " " + m.code());
                }
            }
            boolean known = !goals.isEmpty();
            for (int round = 0; round < LIMIT; round++) {
                if (Thread.currentThread().isInterrupted()) throw new IllegalArgumentException("执行已取消");
                if (allowed.isEmpty()) break;
                List<String> choices = new ArrayList<>(allowed.keySet());
                if (!steps.isEmpty() && known) {
                    choices.removeIf(key -> !goals.contains(key) && !goals.contains(allowed.get(key).name()));
                    if (choices.isEmpty()) break;
                }
                if (!steps.isEmpty() && !known) choices.add(0, "finish");
                if (steps.isEmpty()) choices.add("clarify");
                var observations = steps.stream().map(step -> step.name() + " " + step.code() + " "
                        + step.result().substring(0, Math.min(150, step.result().length()))).toList();
                String key;
                try {
                    var choice = selected.next(question, choices, observations, Math.max(1, timeout - (int)(elapsed(start)/1000)));
                    input += choice.inputTokens();
                    output += choice.outputTokens();
                    key = choice.action();
                    if (!choices.contains(key)) throw new IllegalStateException();
                } catch (RuntimeException invalid) {
                    warnings.add("规划模型不可用或操作无效，已停止。请检查 Ollama 或使用规则查询。");
                    status = "FAILED";
                    break;
                }
                if ("clarify".equals(key)) {
                    status = "CLARIFY";
                    warnings.add("请明确需要查询的原料、替代方向和业务问题。");
                    break;
                }
                if ("finish".equals(key)) break;
                Action chosen = allowed.get(key);
                call(key, "MODEL");
                goals.remove(chosen.name());
                goals.remove(key);
                if (known && goals.isEmpty()) break;
                if (steps.size() + required.size() >= LIMIT) {
                    warnings.add("已达到工具调用上限，请拆分问题。");
                    status = "PARTIAL";
                    break;
                }
            }
            if (!"FAILED".equals(status) && !"CLARIFY".equals(status)) {
                for (String key : List.copyOf(required)) {
                    goals.remove(allowed.get(key).name());
                    call(key, "GUARD");
                }
                if (!goals.isEmpty()) {
                    warnings.add("部分问题尚未查到，请拆分提问。");
                    status = "PARTIAL";
                }
            }
            if (store.load(user.deptId(), false).revision() != snapshot.revision())
                throw new IllegalArgumentException("执行期间目录已更新，结果已丢弃，请重新提问");
            if (!sources.isEmpty()) {
                evidence.verify(sources, user.id());
                for (var e : sources) bindings.check(user.deptId(), user.id(), snapshot.start(),
                        SupplyTools.material(snapshot.catalog(), e.side()), e.documentId(), e.indexVersion());
            }
            if (status.equals("DONE") && steps.stream().anyMatch(step -> !step.ok())) status = "PARTIAL";
            String text = steps.stream().map(Step::result).collect(Collectors.joining("\n"));
            if (comparison != null) text += "\n仅供复核。需在替代分析中确认双方资料并由人工审批。";
            var names = steps.stream().map(Step::name).distinct().toList();
            var answer = new SupplyAssistant.Answer(text, names, steps.isEmpty() ? List.of() : rows, impact, comparison);
            return new Result(status, snapshot.revision(), answer, steps, sources, warnings, elapsed(start), input, output);
        }

        void call(String key, String origin) {
            var a = allowed.remove(key);
            required.remove(key);
            long begin = System.nanoTime();
            String result;
            boolean ok = true;
            try {
                result = query(a);
            } catch (IllegalArgumentException problem) {
                ok = false;
                result = a.material().code() + " " + problem.getMessage();
                warnings.add(result);
            } catch (RuntimeException failure) {
                ok = false;
                result = a.material().code() + " 工具暂不可用，请人工核对";
                warnings.add(result);
            }
            steps.add(new Step(a.name(), a.material().code(), a.target(), origin, ok, result, elapsed(begin)));
        }

        String query(Action a) {
            Material m = a.material();
            String code = m.code();
            Catalog catalog = snapshot.catalog();
            switch (a.name()) {
                case "specification" -> {
                    var result = fields.isEmpty() ? bindings.lookup(user, snapshot, m)
                            : bindings.lookup(user, snapshot, m, fields);
                    warnings.addAll(result.warnings());
                    if (result.sources().isEmpty()) throw new IllegalArgumentException("没有有效规格书证据");
                    var refs = new ArrayList<String>();
                    for (Evidence e : result.sources()) {
                        String id = "S" + (sources.size() + 1);
                        sources.add(new Evidence(code, id, e.documentId(), e.title(), e.page(), e.content(), e.chunkId(), e.indexVersion()));
                        refs.add("[" + id + "]");
                    }
                    return code + " 规格书 " + m.specVersion() + " " + String.join(" ", refs);
                }
                case "compare" -> {
                    comparison = SupplyAnalyzer.analyze(catalog, code, a.target());
                    impact = comparison.impact();
                    String risk = switch (comparison.risk()) {
                        case "BLOCK" -> "存在阻断项，禁止提交";
                        case "REVIEW" -> "存在差异，需人工复核";
                        default -> "规则初筛通过，仍需审批";
                    };
                    return code + " → " + a.target() + "，" + risk + "。"
                            + String.join("。", comparison.reasons()) + " 单位成本变动 "
                            + (comparison.costChangePercent() == null ? "待核实" : comparison.costChangePercent() + "%")
                            + "。" + impactText();
                }
                case "candidate_search" -> {
                    var candidates = SupplyAnalyzer.candidates(catalog, code);
                    rows.addAll(candidates.stream().limit(20).toList());
                    for (var item : candidates.stream().limit(3).toList()) {
                        add(new Action("inventory", item, null));
                        add(new Action("purchase_quote", item, null));
                    }
                    return code + " 初筛候选 " + candidates.size() + " 项，仍需复核。"
                            + String.join("、", candidates.stream().limit(20).map(Material::code).toList());
                }
                case "impact" -> {
                    impact = SupplyAnalyzer.impact(catalog, code);
                    return code + " " + impactText();
                }
                case "supplier_catalog" -> {
                    var material = SupplyTools.material(catalog, code);
                    return code + " " + material.brand() + material.name() + "，供应商 " + material.supplier()
                            + "，每包 " + material.packSize() + material.unit();
                }
                case "inventory", "purchase_quote" -> {
                    var data = (JsonNode) SupplyTools.query(json, a.name(), catalog, json.createObjectNode().put("code", code));
                    boolean stock = a.name().equals("inventory");
                    var value = data.path(stock ? "stockPacks" : "pricePerPack");
                    if (!value.isNumber()) throw new IllegalArgumentException(stock ? "库存待核实" : "报价待核实");
                    return code + (stock ? " 库存 " + value.asText() + " 包" : " 每包报价 " + value.asText() + " 元");
                }
                default -> throw new IllegalArgumentException("不支持该操作");
            }
        }

        String impactText() {
            return "涉及 " + impact.dishes().size() + " 道菜、" + impact.stores().size() + " 家门店。"
                    + String.join("、", impact.stores().stream().limit(10).toList());
        }
    }
}
