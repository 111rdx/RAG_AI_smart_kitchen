package com.ruoyi.supply;

import java.math.BigDecimal;
import java.util.List;

/** 目录中用原料编码和配方编码作为统一引用，配方版本与文档索引批次独立。 */
public final class SupplyTypes {
    private SupplyTypes() {}
    public record Material(String code, String name, String brand, String supplier, String category,
                           String specVersion, String unit, BigDecimal packSize, BigDecimal sodium,
                           String ingredients, String allergens, BigDecimal price, Integer stock) {}
    public record Item(String code, BigDecimal quantity, String unit) {}
    public record Recipe(String code, String name, String type, int version, List<Item> items, List<String> stores) {}
    public record Catalog(List<Material> materials, List<Recipe> recipes) {}
    public record Path(List<String> codes, List<String> names, List<String> stores) {}
    public record Difference(String label, String before, String after, String level) {}
    public record Impact(List<Path> paths, List<String> directRecipes, List<String> intermediates,
                         List<String> dishes, List<String> stores) {}
    public record Analysis(Material source, Material target, String risk, List<String> reasons, List<Difference> differences,
                           Impact impact, BigDecimal costChangePercent, String fingerprint) {}
    public record Evidence(String side, String ref, Long documentId, String title, Integer page, String content,
                           String chunkId, String indexVersion) {}
    public record EvidenceResult(List<Evidence> sources, String summary, List<String> warnings) {}
    public record AnalyzeRequest(String sourceCode, String targetCode, Long sourceDocumentId, Long targetDocumentId,
                                 boolean generate, SupplySafety.Options safety) {
        public AnalyzeRequest(String sourceCode, String targetCode, Long sourceDocumentId, Long targetDocumentId, boolean generate) {
            this(sourceCode, targetCode, sourceDocumentId, targetDocumentId, generate, null);
        }
    }
    public record Report(Analysis analysis, EvidenceResult evidence, String ticket, SupplySafety.Review safety) {
        public Report(Analysis analysis, EvidenceResult evidence, String ticket) { this(analysis, evidence, ticket, null); }
    }
    public record Decision(String action, String comment, String expectedStatus, boolean safetyAcknowledged) {
        public Decision(String action, String comment, String expectedStatus) { this(action, comment, expectedStatus, false); }
    }
    public record Audit(String action, String operator, String comment, String time) {}
    public record Change(long id, String status, String applicant, String createdAt, Report report, List<Audit> history) {}
    public record Workspace(String scope, List<String> permissions, boolean demo, long revision, Catalog catalog) {}
}
