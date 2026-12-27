package com.ruoyi.supply;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static com.ruoyi.supply.SupplyTypes.*;

@Service
@RequiredArgsConstructor
public class SupplyService {
    private final SupplyStore store;
    private final SupplyCatalogs catalogs;
    private final SupplyEvidence evidence;
    private final SupplyBindings bindings;
    private final SupplySafety safety;

    private Workspace view(SupplyActor user, SupplyStore.Snapshot snapshot) {
        return new Workspace(user.scope(), user.permissions(), snapshot.demo(), snapshot.revision(), snapshot.catalog());
    }

    public Workspace workspace(SupplyActor user) {
        return view(user, store.load(user.deptId(), false));
    }

    @Transactional
    public Workspace demo(SupplyActor user, boolean start) {
        user.require("EDIT");
        var old = store.load(user.deptId(), true);
        if (start && (!old.catalog().equals(SupplyCatalogs.EMPTY) || old.demo()))
            throw new IllegalArgumentException("只能在空目录中启用示例");
        if (!start && !old.demo()) throw new IllegalArgumentException("当前不是演示目录");
        Catalog catalog = start ? catalogs.sample() : SupplyCatalogs.EMPTY;
        if (start) SupplyAnalyzer.validate(catalog);
        return view(user, store.save(user, old, catalog, start, null));
    }

    @Transactional
    public Workspace edit(SupplyActor user, long revision, Catalog catalog) {
        user.require("EDIT");
        var old = store.load(user.deptId(), true);
        if (revision != old.revision()) throw new IllegalArgumentException("目录已更新，请刷新后再编辑");
        SupplyCatalogs.checkEdit(old.catalog(), catalog);
        return view(user, store.save(user, old, catalog, old.demo(), null));
    }

    // 模型和检索调用不持有数据库锁。客户端提交时只能引用服务端生成的短期票据。
    public Report analyze(SupplyActor user, AnalyzeRequest query) {
        var current = store.load(user.deptId(), false);
        var result = SupplyAnalyzer.analyze(current.catalog(), query.sourceCode(), query.targetCode());
        bindings.check(user.deptId(), user.id(), current.start(), result.source(), query.sourceDocumentId(), null);
        bindings.check(user.deptId(), user.id(), current.start(), result.target(), query.targetDocumentId(), null);
        EvidenceResult sources = evidence.collect(query, result, user.id());
        boolean complete = sources.sources().stream().anyMatch(e -> "SOURCE".equals(e.side()))
                && sources.sources().stream().anyMatch(e -> "TARGET".equals(e.side()));
        if (complete) bindings.verify(user.deptId(), user.id(), current.start(), result, sources.sources());
        boolean apply = complete && user.permissions().contains("APPLY") && !"BLOCK".equals(result.risk());
        var review = safety.review(query.safety(), result, sources, user.id());
        var report = new Report(result, sources, apply ? UUID.randomUUID().toString() : null, review);
        if (apply) store.draft(user, current.revision(), report);
        return report;
    }

    @Scheduled(fixedDelay = 900000, initialDelay = 900000)
    public void expire() {
        store.expireDrafts();
    }

    @Transactional
    public Change apply(SupplyActor user, String ticket, String comment) {
        return apply(user, ticket, comment, false);
    }

    @Transactional
    public Change apply(SupplyActor user, String ticket, String comment, boolean safetyAcknowledged) {
        user.require("APPLY");
        var current = store.load(user.deptId(), true);
        var draft = store.ownedDraft(user, current.start(), ticket);
        if (draft.created().isBefore(LocalDateTime.now().minusMinutes(30)))
            throw new IllegalArgumentException("分析已超过 30 分钟，请重新分析");
        verify(user.deptId(), current, draft);
        acknowledge(draft.report(), safetyAcknowledged);
        store.transition(user, draft, "PURCHASE", "SUBMIT", auditNote(comment, draft.report(), safetyAcknowledged));
        return store.one(user.deptId(), current.start(), draft.id());
    }

    @Transactional(readOnly = true)
    public List<Change> list(SupplyActor user) {
        return store.list(user);
    }

    @Transactional
    public Change decide(SupplyActor user, long id, Decision decision) {
        var current = store.load(user.deptId(), true);
        var req = store.active(user.deptId(), current.start(), id);
        if (!req.status().equals(decision.expectedStatus()))
            throw new IllegalArgumentException("审批阶段已改变，请刷新后核对当前状态");
        String action = decision.action();
        String next;
        switch (req.status()) {
            case "PURCHASE", "RD" -> {
                user.require(req.status());
                if (Objects.equals(req.purchaseId(), user.id()))
                    throw new IllegalArgumentException("采购与研发必须由两位不同人员审核");
                if ("REJECT".equals(action)) next = "REJECTED";
                else if ("APPROVE".equals(action)) next = "PURCHASE".equals(req.status()) ? "RD" : "APPROVED";
                else throw new IllegalArgumentException("当前状态仅支持通过或驳回");
            }
            case "APPROVED" -> {
                user.require("PUBLISH");
                if ("REJECT".equals(action)) next = "REJECTED";
                else if ("PUBLISH".equals(action)) next = "PUBLISHED";
                else throw new IllegalArgumentException("当前状态仅支持发布或退回");
            }
            default -> throw new IllegalArgumentException("该申请已结束，不能重复处理");
        }
        String note = note(decision.comment(), !"PUBLISH".equals(action));
        if (!"REJECT".equals(action)) {
            acknowledge(req.report(), decision.safetyAcknowledged());
            verify(user.deptId(), current, req);
            note = auditNote(note, req.report(), decision.safetyAcknowledged());
        }
        if ("PUBLISHED".equals(next)) {
            Catalog revised = SupplyCatalogs.replace(current.catalog(), req.report().analysis());
            store.save(user, current, revised, current.demo(), id);
        }
        store.transition(user, req, next, action, note);
        return store.one(user.deptId(), current.start(), id);
    }

    private void verify(long snapshotDept, SupplyStore.Snapshot snapshot, SupplyStore.Request req) {
        var prior = req.report().analysis();
        var now = SupplyAnalyzer.analyze(snapshot.catalog(), prior.source().code(), prior.target().code());
        if (!now.fingerprint().equals(prior.fingerprint()) || !now.risk().equals(prior.risk()))
            throw new IllegalArgumentException("配方、门店或原料数据已变更，请重新分析后提交");
        if ("BLOCK".equals(now.risk())) throw new IllegalArgumentException("存在阻断项，不能提交或发布");
        bindings.verify(snapshotDept, req.owner(), snapshot.start(), now, req.report().evidence().sources());
        evidence.verify(req.report().evidence().sources(), req.owner());
        safety.verify(req.report().safety(), req.owner());
    }

    private void acknowledge(Report report, boolean accepted) {
        if (report.safety() != null && !accepted)
            throw new IllegalArgumentException("请先核对食品安全审查中的资料缺口、外部线索及人工待核查项，再确认继续");
    }

    private String auditNote(String comment, Report report, boolean accepted) {
        String text = note(comment, false);
        String suffix = report.safety() != null && accepted ? "\n[安全复核确认] 已阅读资料缺口与待核查项，仍须人工确认实际批次及检测结果。" : "";
        return text.substring(0, Math.min(text.length(), 900)) + suffix;
    }

    private String note(String value, boolean required) {
        String text = value == null ? "" : value.strip();
        if (required && text.isEmpty()) throw new IllegalArgumentException("请填写审核意见");
        if (text.length() > 1000) throw new IllegalArgumentException("意见上限 1000 字");
        return text;
    }
}
