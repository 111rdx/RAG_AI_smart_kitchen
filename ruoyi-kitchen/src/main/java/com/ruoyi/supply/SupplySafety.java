package com.ruoyi.supply;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import static com.ruoyi.supply.SupplyTypes.*;

/** 审查资料和公开线索，不以模型或关键词代替实物检验及食品标准判定。 */
@Service
@RequiredArgsConstructor
public class SupplySafety {
    private final SupplyEvidence evidence;
    private final TavilyMcp external;
    private final NoticeDigest digest;

    // Only reuse a recent successful public lookup for the same user and exact pair.
    private record Lookup(long owner, List<String> queries) {}
    private record Recent(Instant until, TavilyMcp.Search result) {}
    private final Map<Lookup, Recent> previews = Collections.synchronizedMap(new LinkedHashMap<>() {
        @Override protected boolean removeEldestEntry(Map.Entry<Lookup, Recent> entry) { return size() > 128; }
    });

    private final Map<Lookup, CompletableFuture<TavilyMcp.Search>> active = new ConcurrentHashMap<>();

    TavilyMcp.Search preview(Analysis analysis, long owner) {
        var key = new Lookup(owner, List.of(query(analysis.source(), ""), query(analysis.target(), "")));
        var pending = new CompletableFuture<TavilyMcp.Search>();
        var existing = active.putIfAbsent(key, pending);
        if (existing != null) return existing.join();
        try {
            var cached = previews.get(key);
            var search = cached != null && cached.until().isAfter(Instant.now()) ? cached.result() : null;
            if (search == null) {
                search = digest.summarize(external.search(key.queries()), analysis, "", "");
                if (Set.of("REFERENCES_FOUND", "NO_RESULTS").contains(search.status()))
                    previews.put(key, new Recent(Instant.now().plusSeconds(120), search));
            }
            pending.complete(search);
            return search;
        } catch (RuntimeException | Error failure) {
            pending.completeExceptionally(failure);
            throw failure;
        } finally {
            active.remove(key, pending);
        }
    }

    public record Options(boolean externalSearch, String sourceBatch, String targetBatch, String foodCategory,
                          String intendedUse, Long sourceLabDocumentId, Long targetLabDocumentId) {}
    public record Finding(String code, String level, String title, String detail) {}
    public record Lab(String side, Long documentId, String title, String indexVersion, String declaredBatch,
                      boolean batchMentioned, String excerpt) {}
    public record Review(String status, String checkedAt, Options input, List<Finding> findings, List<Lab> labs,
                         String externalStatus, List<TavilyMcp.Reference> references, List<String> warnings, NoticeDigest.Summary summary) {}

    public Map<String, Object> config() {
        return Map.of("externalConfigured", external.configured(), "provider", "Tavily MCP",
                "sourceDomains", TavilyMcp.DOMAINS,
                "disclosure", "仅发送双方原料名称、品牌、供应商和填写的批次用于搜索，不发送规格书、检测报告正文或账号信息。");
    }

    Options normalize(Options input) {
        if (input == null) return new Options(false, "", "", "", "", null, null);
        return new Options(input.externalSearch(), text(input.sourceBatch(), 80), text(input.targetBatch(), 80),
                text(input.foodCategory(), 120), text(input.intendedUse(), 300), input.sourceLabDocumentId(), input.targetLabDocumentId());
    }

    public Review review(Options raw, Analysis analysis, EvidenceResult sources, long owner) {
        Options input = normalize(raw);
        var findings = new ArrayList<Finding>();
        var labs = new ArrayList<Lab>();
        for (String side : List.of("SOURCE", "TARGET")) {
            Material m = "SOURCE".equals(side) ? analysis.source() : analysis.target();
            String label = "SOURCE".equals(side) ? "原料" : "候选";
            String batch = "SOURCE".equals(side) ? input.sourceBatch() : input.targetBatch();
            Long labId = "SOURCE".equals(side) ? input.sourceLabDocumentId() : input.targetLabDocumentId();
            if (m.ingredients() == null || m.ingredients().isBlank())
                findings.add(new Finding(side + "_INGREDIENTS", "REVIEW", label + "配料声明缺失", "请补充完整配料表，无法据当前目录判断成分风险。"));
            if (batch.isBlank()) findings.add(new Finding(side + "_BATCH", "REVIEW", label + "批次未填写",
                    "公告与检测报告需匹配实际采购批次，当前无法核对。"));
            if (sources.sources().stream().noneMatch(s -> side.equals(s.side())))
                findings.add(new Finding(side + "_SPEC", "REVIEW", label + "缺少规格书证据", "请先绑定并检索本人已发布的当前规格书。"));
            if (labId == null) findings.add(new Finding(side + "_LAB", "REVIEW", label + "未选择检测报告",
                    "无法核查该批次检测项目、结果与适用限量。报告需由审核人员核对真实性和适用性。"));
            else {
                var doc = evidence.selected(labId, owner);
                String body = Objects.toString(doc.getContent(), "");
                boolean mentioned = !batch.isBlank() && token(body, batch);
                String excerpt = excerpt(body, batch);
                labs.add(new Lab(side, doc.getId(), doc.getTitle(), doc.getIndexVersion(), batch, mentioned, excerpt));
                findings.add(new Finding(side + "_LAB_CHECK", "REVIEW", label + "检测报告待人工核查",
                        batch.isBlank() ? "已提取报告内容，未提供实际批次，请人工确认报告适用范围。"
                                : mentioned ? "报告正文含所填批次文本，尚未验证原料归属、生产日期、检测值、单位、检验机构及报告真伪。"
                                : "未在报告正文匹配到所填批次，请核对批次、原料归属和报告全文。"));
            }
        }
        if (!Objects.equals(analysis.source().allergens(), analysis.target().allergens()))
            findings.add(new Finding("ALLERGEN_CHANGE", "REVIEW", "过敏原声明发生变化", "请核查新增或缺失的声明，并确认标签及交叉接触控制措施。"));
        findings.add(new Finding("ADDITIVE_STANDARD", "REVIEW", "添加剂与适用标准待核查",
                input.foodCategory().isBlank() || input.intendedUse().isBlank()
                        ? "请补充食品类别和预期用途，再核对适用标准、具体物质、实际添加量、单位与使用条件。"
                        : "已记录食品类别和用途。尚未接入经维护的标准限量库与实际添加量计算，不能据此认定合规或超标。"));
        findings.add(new Finding("PHYSICAL_TEST", "INFO", "资料审查不能证明实物无风险", "配料声明未标注或搜索无结果均不代表不存在污染、违法添加或批次风险。"));
        TavilyMcp.Search search;
        if (!input.externalSearch()) search = new TavilyMcp.Search("NOT_REQUESTED", List.of(), List.of("本次未检索外部公告。"));
        else if (input.sourceBatch().isBlank() && input.targetBatch().isBlank()) search = preview(analysis, owner);
        else search = digest.summarize(external.search(List.of(query(analysis.source(), input.sourceBatch()),
                query(analysis.target(), input.targetBatch()))), analysis, input.sourceBatch(), input.targetBatch());
        return new Review("NEEDS_REVIEW", Instant.now().toString(), input, List.copyOf(findings), List.copyOf(labs),
                search.status(), search.references(), search.warnings(), search.summary());
    }

    void verify(Review review, long owner) {
        if (review == null) return; // 历史快照没有安全审查字段，保留原审批行为。
        for (Lab lab : review.labs()) {
            var current = evidence.selected(lab.documentId(), owner);
            if (!lab.indexVersion().equals(current.getIndexVersion()))
                throw new IllegalArgumentException("检测报告已更新，请重新分析后提交或审批");
        }
    }

    private static String query(Material material, String batch) {
        return material.supplier() + " " + material.brand() + " " + material.name()
                + (batch.isBlank() ? "" : " 批次 " + batch) + " 食品 抽检 不合格 召回 风险公告";
    }

    static boolean token(String body, String batch) {
        return Pattern.compile("(?<![A-Za-z0-9_.-])" + Pattern.quote(batch) + "(?![A-Za-z0-9_.-])").matcher(body).find();
    }

    private static String excerpt(String body, String batch) {
        if (body.isBlank()) return "报告没有可提取的正文，请检查是否为扫描件并补充文字版。";
        int found = batch.isBlank() ? -1 : body.indexOf(batch);
        int start = found < 0 ? 0 : Math.max(0, found - 250);
        return body.substring(start, Math.min(body.length(), start + 1800));
    }

    private static String text(String value, int max) {
        String result = value == null ? "" : value.strip();
        if (result.length() > max || result.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("安全审查输入过长或含控制字符");
        return result;
    }
}
