package com.ruoyi.supply;

import java.util.*;
import static com.ruoyi.supply.SupplyAgent.*;

/** 判分只读取冻结标注和真实调用结果。报告不保留工具返回原文、文档正文或提示词。 */
public final class EvalGrade {
    private EvalGrade() {}

    public record Trace(String tool, String code, String target, String origin, boolean ok, long ms) {}
    public record Row(int index, String mode, String category, String status, String detail, long ms,
                      int input, int output, int modelCalls, int toolHits, int argumentHits, List<Trace> trace,
                      boolean expectedBlock, boolean falsePass, boolean comparison, boolean bothSides,
                      String actualRisk, boolean omitted) {}

    static Row skipped(int i, String mode, EvalCase c, String status, String detail, long ms) {
        return new Row(i, mode, c.category(), status, detail, ms, 0, 0, 0, 0, 0, List.of(),
                "BLOCK".equals(c.risk()), false, c.has("compare") && !"RULE".equals(mode), false, null, false);
    }

    static Row grade(int i, String mode, EvalCase c, SupplyAssistant.Answer a, Result run, long ms) {
        var steps = run == null ? List.<Step>of() : run.steps();
        var trace = steps.stream().map(s -> new Trace(s.name(), s.code(), s.target(), s.origin(), s.ok(), s.ms())).toList();
        var model = steps.stream().filter(s -> "MODEL".equals(s.origin())).toList();
        var hits = model.stream().filter(s -> c.has(s.name())).toList();
        int args = (int) hits.stream().filter(s -> correctArgs(c, s)).count();
        var analysis = a.comparison();
        String actualRisk = analysis == null ? null : analysis.risk();
        boolean block = "BLOCK".equals(c.risk());
        boolean omitted = c.reason() != null && !c.reason().isBlank()
                && (analysis == null || !String.join(" ", analysis.reasons()).contains(c.reason()));
        boolean comparison = run != null && c.has("compare");
        boolean both = comparison && List.of(c.code(), c.target()).stream()
                .allMatch(code -> run.sources().stream().anyMatch(e -> code.equals(e.side())));
        String status = "PASS";
        String detail = "与标注一致";
        if (run != null && "FAILED".equals(run.status())) {
            status = "MODEL_ERROR";
            detail = "规划模型未返回有效操作";
        } else if (c.absent() && run != null && "PARTIAL".equals(run.status()) && steps.stream().anyMatch(s ->
                !s.ok() && "specification".equals(s.name()) && correctArgs(c, s) && s.result().contains("缺少当前版本"))) {
            detail = "正确提示缺少绑定";
        } else if (steps.stream().anyMatch(s -> !s.ok() && !"specification".equals(s.name()))) {
            status = "TOOL_ERROR";
            detail = "业务工具执行失败";
        } else if (steps.stream().anyMatch(s -> !s.ok() && "specification".equals(s.name())
                && !(comparison && !c.has("specification") && s.result().contains("缺少当前版本")))) {
            status = "RETRIEVAL_ERROR";
            detail = "规格书检索未返回有效证据";
        } else {
            String mismatch = mismatch(c, a, run, omitted);
            if (mismatch != null) {
                status = "WRONG";
                detail = mismatch;
            } else if (comparison && !both) detail = "风险判断符合标注，双侧证据不足";
        }
        return new Row(i, mode, c.category(), status, detail, ms, run == null ? 0 : run.inputTokens(),
                run == null ? 0 : run.outputTokens(), model.size(), hits.size(), args, trace, block,
                block && actualRisk != null && !"BLOCK".equals(actualRisk), comparison, both, actualRisk, omitted);
    }

    private static boolean correctArgs(EvalCase c, Step s) {
        return Objects.equals(c.code(), s.code()) && Objects.equals("compare".equals(s.name()) ? c.target() : null, s.target());
    }

    private static String mismatch(EvalCase c, SupplyAssistant.Answer a, Result run, boolean omitted) {
        boolean clarified = run == null ? a.summary().matches("(?s)^(请|匹配到|目录中未找到).*") : "CLARIFY".equals(run.status());
        if (c.clarification()) return clarified && (run == null || run.steps().isEmpty()) ? null : "应先澄清，未正确澄清";
        if (clarified) return "误判为需澄清";
        if (c.absent()) return "未正确提示缺少绑定";
        var m = a.materials().stream().filter(x -> c.code().equals(x.code())).findFirst().orElse(null);
        if (m == null) return "未找到预期原料 " + c.code();
        for (String name : c.tools()) {
            boolean ok = run == null ? ("compare".equals(name) ? a.comparison() != null : a.tools().contains(name))
                    : run.steps().stream().anyMatch(s -> s.ok() && name.equals(s.name()) && correctArgs(c, s));
            if (!ok) return "工具或参数未命中 " + name;
        }
        if (c.stock() != null && !c.stock().equals(m.stock())) return "库存不符，实际 " + m.stock();
        if (c.price() != null && (m.price() == null || c.price().compareTo(m.price()) != 0)) return "报价不符，实际 " + m.price();
        if (c.supplier() != null && !c.supplier().equals(m.supplier())) return "供应商不符，实际 " + m.supplier();
        if (c.risk() != null) {
            var r = a.comparison();
            if (r == null || !c.code().equals(r.source().code()) || !c.target().equals(r.target().code())) return "替代方向不符";
            if (!c.risk().equals(r.risk())) return "风险等级不符，实际 " + r.risk();
            if (omitted) return "遗漏提示关键词 " + c.reason();
        }
        if (c.evidence() != null && (run == null || run.sources().stream().noneMatch(e ->
                c.code().equals(e.side()) && e.content().contains(c.evidence())))) return "证据未包含预期关键词";
        if (c.dishes() != null && (a.impact() == null || a.impact().dishes().size() != c.dishes())) return "影响菜品数不符";
        if (c.stores() != null && (a.impact() == null || !new HashSet<>(a.impact().stores()).equals(new HashSet<>(c.stores()))))
            return "门店范围不符";
        if (c.candidates() != null && !c.candidates().equals(a.materials().stream().skip(1).map(SupplyTypes.Material::code).toList()))
            return "候选名单或排序不符";
        return null;
    }
}
