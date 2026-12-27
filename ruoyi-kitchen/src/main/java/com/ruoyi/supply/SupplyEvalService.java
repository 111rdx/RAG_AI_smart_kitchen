package com.ruoyi.supply;

import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;
import static com.ruoyi.supply.EvalCase.require;
import static com.ruoyi.supply.SupplyTypes.*;

@Service
public class SupplyEvalService {
    public record Book(String id, String name, String kind, int version, boolean locked, long revision, int count) {}
    public record Dataset(Book book, List<EvalCase> cases) {}
    public record Edit(String id, String name, String kind, int version, long revision, JsonNode cases) {}
    public record Request(String id, int version, long revision, boolean rules, List<String> models, int limit) {}
    public record Summary(Book book, long revision, List<String> modes, int size) {}
    public record Check(int index, String mode, String status, String detail) {}
    public record Plan(Summary summary, List<EvalCase> cases, List<SupplyBindings.Binding> bindings, List<Check> checks) {}
    public record Proposal(String model, List<String> codes, int count) {}

    private final SupplyStore store;
    private final SupplyBindings bindings;
    private final SupplyAgent agent;
    private final SupplyPlanner planner;
    private final EvalRepository repo;
    private final Dataset builtin;
    private final List<String> models;
    private final Catalog sample;
    private final ObjectMapper strict = JsonMapper.builder().disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT).enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    public SupplyEvalService(SupplyStore store, SupplyBindings bindings, SupplyAgent agent, SupplyPlanner planner,
                             EvalRepository repo, SupplyCatalogs catalogs,
                             @Value("${supply.eval.models:}") String extra) throws IOException {
        this.store = store;
        this.bindings = bindings;
        this.agent = agent;
        this.planner = planner;
        this.repo = repo;
        this.sample = catalogs.sample();
        var names = new LinkedHashSet<String>();
        names.add(planner.modelName());
        Arrays.stream(extra.split(",")).map(String::strip).filter(s -> !s.isEmpty()).forEach(names::add);
        names.remove("RULE");
        models = List.copyOf(names);
        try (var in = new ClassPathResource("supply/benchmark.json").getInputStream()) {
            var cases = parse(strict.readTree(in));
            require(cases.size() == 50, "内置基准应为 50 题");
            builtin = new Dataset(new Book("builtin","内置基准 · 初始演示目录","BUILTIN",1,true,0,50), cases);
        }
    }

    public List<EvalCase> parse(JsonNode input) {
        require(input != null && input.isArray() && input.size() <= 200, "请提供最多 200 题的数组");
        var rows = new ArrayList<EvalCase>();
        var keys = new HashSet<String>();
        for (var item : input) {
            try {
                require(item.isObject(), "题目应为对象");
                var c = strict.treeToValue(item, EvalCase.class);
                c.validate();
                require(keys.add(c.key()), "重复问题");
                rows.add(c);
            } catch (IOException | IllegalArgumentException e) {
                throw new IllegalArgumentException("第 " + (rows.size()+1) + " 题：" +
                        (e instanceof IOException ? "请核对字段名、数字及列表格式" : e.getMessage()));
            }
        }
        return List.copyOf(rows);
    }

    public Map<String,Object> center(SupplyActor u) {
        var books = new ArrayList<>(List.of(builtin.book()));
        books.addAll(repo.books(u));
        return Map.of("books", books, "models", models, "history", repo.history(u));
    }

    @Transactional(readOnly = true)
    public Dataset get(SupplyActor u, String id) {
        return "builtin".equals(id) ? builtin : repo.dataset(u, id);
    }

    @Transactional
    public Dataset save(SupplyActor u, Edit edit) {
        require(edit.name() != null && !edit.name().isBlank() && edit.name().length() <= 80, "题库名需为 1 至 80 字");
        require(edit.kind() != null && Set.of("CUSTOM","REGRESSION","HOLDOUT").contains(edit.kind()), "题库类型不支持");
        var cases = parse(edit.cases());
        var snapshot = store.load(u.deptId(), true);
        require(snapshot.revision() > 0 && edit.revision() == snapshot.revision(), "请先加载最新目录，再核对标注");
        String id = edit.id() == null ? UUID.randomUUID().toString() : edit.id();
        if (edit.id() == null) require(edit.version() == 0, "新建题库版本无效");
        else {
            var old = get(u, id).book();
            require(!old.locked() && old.version() == edit.version() && old.kind().equals(edit.kind()), "题库已锁定或版本、类型不一致");
        }
        boolean holdout = "HOLDOUT".equals(edit.kind());
        var excluded = new HashSet<String>();
        if (holdout) builtin.cases().forEach(c -> excluded.add(c.key()));
        repo.otherCases(u, id, holdout).forEach(c -> excluded.add(c.key()));
        for (var c : cases) require(!excluded.contains(c.key()), "留出集须独立，重复问题：" + c.question());
        var book = new Book(id, edit.name().strip(), edit.kind(), edit.version()+1, false, edit.revision(), cases.size());
        repo.save(u, book, cases);
        return new Dataset(book, cases);
    }

    @Transactional
    public Dataset lock(SupplyActor u, String id, int version) {
        var snapshot = store.load(u.deptId(), true);
        var data = get(u, id);
        var b = data.book();
        require("HOLDOUT".equals(b.kind()) && !b.locked() && b.version() == version && b.count() > 0
                && b.revision() == snapshot.revision(), "请核对留出集版本、目录及题量");
        requireReviewed(data);
        var locked = new Book(id, b.name(), b.kind(), version+1, true, b.revision(), b.count());
        repo.save(u, locked, data.cases());
        return new Dataset(locked, data.cases());
    }

    private static void requireReviewed(Dataset data) {
        long pending = data.cases().stream().filter(EvalCase::needsReview).count();
        require(pending == 0, "还有 " + pending + " 道题待标注，请在题库管理中核对答案");
    }

    public List<String> propose(SupplyActor u, Proposal p) {
        require(p.model() != null && models.contains(p.model()) && p.count() > 0 && p.count() <= 10
                && p.codes() != null && !p.codes().isEmpty() && p.codes().size() <= 10, "请选择模型、1 至 10 种原料和题数");
        var catalog = store.load(u.deptId(), false).catalog();
        var materials = p.codes().stream().map(code -> SupplyTools.material(catalog, code))
                .map(m -> m.code() + " " + m.name()).toList();
        return planner.forModel(p.model()).propose(materials, p.count());
    }

    private record Env(SupplyStore.Snapshot snapshot, Map<String,Material> materials, List<SupplyBindings.Binding> docs) {}

    private Env environment(SupplyActor u) {
        var snapshot = store.load(u.deptId(), false);
        var map = snapshot.catalog().materials().stream().collect(Collectors.toMap(Material::code, m -> m));
        var docs = bindings.list(u).stream().filter(b -> {
            var m = map.get(b.code());
            return m != null && b.specVersion().equals(m.specVersion()) && b.supplier().equals(m.supplier());
        }).sorted(Comparator.comparing(SupplyBindings.Binding::code)).toList();
        return new Env(snapshot, map, docs);
    }

    @Transactional(readOnly = true)
    public Plan preview(SupplyActor u, Request request) {
        var set = get(u, request.id());
        var b = set.book();
        require(b.version() == request.version() && b.count() > 0, "题库为空或版本已变化");
        requireReviewed(set);
        require(!"HOLDOUT".equals(b.kind()) || b.locked(), "留出测试集请先锁定");
        var env = environment(u);
        require(env.snapshot().revision() == request.revision(), "目录已更新，请刷新");
        var modes = new ArrayList<String>();
        if (request.rules()) modes.add("RULE");
        if (request.models() != null) for (var name : request.models()) {
            require(name != null && models.contains(name) && !modes.contains(name), "模型未配置或重复");
            modes.add(name);
        }
        require(!modes.isEmpty() && modes.size() <= 4 && (request.limit() == 0 || request.limit() == 5), "请选 1 至 4 个评测对象及有效题量");
        var cases = request.limit() == 0 ? set.cases() : set.cases().stream().limit(5).toList();
        var checks = new ArrayList<Check>();
        for (int i=0; i<cases.size(); i++) {
            var c = cases.get(i);
            String issue = issue(b, c, env);
            for (String mode : modes) {
                if ("RULE".equals(mode) && c.has("specification")) checks.add(new Check(i, mode, "UNSUPPORTED","规则问答无规格书检索"));
                else if (issue != null) checks.add(new Check(i, mode, "ENV", issue));
                else {
                    String warning = "";
                    if (!"RULE".equals(mode) && c.has("compare")) {
                        var missing = List.of(c.code(),c.target()).stream().filter(code -> !bound(env,code)).toList();
                        if (!missing.isEmpty()) warning = "仅评风险，缺绑定 " + String.join("、",missing);
                    }
                    checks.add(new Check(i, mode, "READY", warning));
                }
            }
        }
        return new Plan(new Summary(b, request.revision(), modes, cases.size()), cases, env.docs(), checks);
    }

    private boolean bound(Env env, String code) { return env.docs().stream().anyMatch(d -> d.code().equals(code)); }

    private String issue(Book b, EvalCase c, Env env) {
        boolean demo = "BUILTIN".equals(b.kind());
        if (!demo && b.revision() != env.snapshot().revision()) return "标注目录为 v" + b.revision() + "，请复核标注";
        if (demo && !env.snapshot().demo()) return "内置题需要初始演示目录";
        if (!c.clarification()) {
            var codes = new ArrayList<>(List.of(c.code()));
            if (c.target() != null) codes.add(c.target());
            if (c.candidates() != null) codes.addAll(c.candidates());
            for (String code : codes) {
                if (!env.materials().containsKey(code)) return "原料不存在 " + code;
                if (demo && !SupplyTools.material(sample,code).equals(env.materials().get(code))) return code + " 与初始原料不一致";
            }
        }
        if (demo && (c.has("impact") || c.has("candidate_search") || c.has("compare"))
                && !sample.recipes().equals(env.snapshot().catalog().recipes())) return "配方已偏离初始目录";
        if (demo && (c.has("candidate_search") || c.clarification()) && !sample.materials().equals(env.snapshot().catalog().materials()))
            return "原料目录已偏离基准";
        if (c.has("specification") && c.absent() == bound(env,c.code()))
            return c.code() + (c.absent() ? " 已绑定，无法测试缺资料" : " 缺少当前版本个人规格书");
        return null;
    }

    @Transactional
    public EvalRepository.Report start(SupplyActor u, Request request) {
        var plan = preview(u, request);
        return repo.report(u, repo.create(u, plan));
    }

    public EvalGrade.Row next(SupplyActor u, String id, int offset) {
        var lease = UUID.randomUUID().toString();
        var plan = repo.claim(u, id, offset, lease);
        try {
            var check = plan.checks().get(offset);
            var c = plan.cases().get(check.index());
            var row = execute(u, plan, check, c);
            repo.finish(id, offset, lease, row);
            return row;
        } catch (RuntimeException e) {
            repo.release(id, lease);
            throw e;
        }
    }

    private boolean changed(SupplyActor u, Plan plan, EvalCase c, boolean rules) {
        var env = environment(u);
        if (plan.summary().revision() != env.snapshot().revision()) return true;
        if (rules || !c.has("compare") && !c.has("specification")) return false;
        return !plan.bindings().stream().filter(d -> d.code().equals(c.code()) || d.code().equals(c.target())).toList()
                .equals(env.docs().stream().filter(d -> d.code().equals(c.code()) || d.code().equals(c.target())).toList());
    }

    private EvalGrade.Row execute(SupplyActor u, Plan plan, Check check, EvalCase c) {
        int i = check.index();
        String mode = check.mode();
        boolean rules = "RULE".equals(mode);
        if (!"READY".equals(check.status())) return EvalGrade.skipped(i, mode, c, check.status(), check.detail(), 0);
        if (changed(u, plan, c, rules)) return EvalGrade.skipped(i,mode,c,"ENV","目录或规格书版本已变化",0);
        if (!rules && !models.contains(mode)) return EvalGrade.skipped(i,mode,c,"UNSUPPORTED","模型已移除",0);
        long start = System.nanoTime();
        EvalGrade.Row row;
        try {
            var run = rules ? null : agent.ask(u, c.question(), planner.forModel(mode));
            var answer = rules ? SupplyAssistant.ask(store.load(u.deptId(), false).catalog(), c.question()) : run.answer();
            row = EvalGrade.grade(i, mode, c, answer, run, (System.nanoTime()-start)/1000000);
        } catch (IllegalArgumentException e) {
            String message = Objects.toString(e.getMessage(),"");
            boolean failed = !rules && message.startsWith("Agent");
            row = EvalGrade.skipped(i, mode, c, failed ? "MODEL_ERROR" : "TOOL_ERROR",
                    failed ? "Agent 超时、繁忙或不可用" : "无法完成业务查询", (System.nanoTime()-start)/1000000);
        }
        return changed(u,plan,c,rules) ? EvalGrade.skipped(i,mode,c,"ENV","执行期间目录或规格书变化",row.ms()) : row;
    }
}
