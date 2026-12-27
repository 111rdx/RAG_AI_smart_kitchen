package com.ruoyi.supply;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EvalCase(String question, String code, List<String> tools, String target, String risk, String reason,
                       Integer stock, BigDecimal price, String supplier, Integer dishes, List<String> stores,
                       List<String> candidates, String evidence, Boolean missing, Boolean clarify,
                       Boolean pending, String reference, String source) {
    static final Set<String> TOOLS = Set.of("inventory","purchase_quote","supplier_catalog","compare",
            "impact","candidate_search","specification");

    static void require(boolean valid, String message) {
        if (!valid) throw new IllegalArgumentException(message);
    }

    boolean needsReview() { return Boolean.TRUE.equals(pending); }
    boolean clarification() { return Boolean.TRUE.equals(clarify); }
    boolean absent() { return Boolean.TRUE.equals(missing); }
    boolean has(String name) { return tools != null && tools.contains(name); }
    String category() { return clarification() ? "clarify" : tools.size() > 1 ? "multi" : tools.get(0); }
    String key() {
        return Normalizer.normalize(question, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("[\\s\\p{P}]+", "");
    }
    private static boolean validCode(String value) {
        return value != null && value.matches("[A-Z0-9_-]{1,40}");
    }
    private static boolean text(String s, int max) { return s != null && !s.isBlank() && s.length() <= max; }
    private static boolean unique(List<String> values, int limit) {
        return values.size() <= limit && values.stream().allMatch(v -> text(v, 100))
                && new HashSet<>(values).size() == values.size();
    }

    void validate() {
        require(text(question, 500) && !key().isEmpty(), "请输入 1 至 500 字的问题");
        require(source == null || text(source, 250), "来源最多 250 字");
        require(reference == null || text(reference, 2000), "参考答案最多 2000 字");
        if (needsReview()) {
            require(code == null && (tools == null || tools.isEmpty()) && !absent() && !clarification()
                    && target == null && risk == null && reason == null && stock == null && price == null
                    && supplier == null && dishes == null && stores == null && candidates == null && evidence == null,
                    "待标注题请只填写问题、来源和参考答案，完成标注后清除待标注标记");
            return;
        }
        if (clarification()) {
            require(code == null && (tools == null || tools.isEmpty()) && !absent() && target == null && risk == null
                    && reason == null && stock == null && price == null && supplier == null && dishes == null
                    && stores == null && candidates == null && evidence == null, "澄清题只需填写问题和澄清标记");
            return;
        }
        require(validCode(code), "原料编码格式错误");
        require(tools != null && !tools.isEmpty() && unique(tools, 7) && TOOLS.containsAll(tools), "请选择有效且不重复的工具");
        require(has("inventory") ? stock != null && stock >= 0 : stock == null, "库存题需独立标注非负整数库存");
        require(has("purchase_quote") ? price != null && price.signum() >= 0 && price.precision() <= 20
                && Math.abs((long) price.scale()) <= 12 : price == null, "报价题需标注有效单价");
        require(has("supplier_catalog") ? text(supplier, 150) : supplier == null, "供应商题需标注供应商名称");
        require(has("compare") ? validCode(target) && !code.equals(target) && risk != null
                && Set.of("OK","REVIEW","BLOCK").contains(risk) && (reason == null || reason.length() <= 200)
                : target == null && risk == null && reason == null, "替代题需不同的目标编码和有效风险等级");
        require(has("impact") ? (dishes != null || stores != null) && (dishes == null || dishes >= 0)
                && (stores == null || unique(stores, 200)) : dishes == null && stores == null, "影响题需标注菜品数或门店列表");
        require(has("candidate_search") ? !has("compare") && candidates != null && unique(candidates, 20)
                && candidates.stream().allMatch(EvalCase::validCode) && !candidates.contains(code)
                : candidates == null, "候选题需按顺序标注候选编码，不能与替代判断混用");
        require(has("specification") ? absent() ? evidence == null && tools.size() == 1 : text(evidence, 200)
                : !absent() && evidence == null, "规格书需标注证据关键词，或单独测试缺资料");
    }
}
