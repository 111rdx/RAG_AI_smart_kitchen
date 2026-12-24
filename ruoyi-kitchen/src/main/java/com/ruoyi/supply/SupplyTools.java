package com.ruoyi.supply;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import static com.ruoyi.supply.SupplyTypes.*;

/** MCP 和 Agent 共用的只读目录操作，调用方必须先限定部门快照。 */
final class SupplyTools {
    private SupplyTools() {}

    static Material material(Catalog catalog, String code) {
        return catalog.materials().stream().filter(row -> row.code().equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("当前目录没有该原料"));
    }

    static Object query(ObjectMapper json, String name, Catalog catalog, JsonNode args) {
        String code = args.path("code").textValue();
        if ("impact".equals(name)) return SupplyAnalyzer.impact(catalog, code);
        if ("candidate_search".equals(name)) return page(SupplyAnalyzer.candidates(catalog, code), args);
        if ("supplier_catalog".equals(name)) {
            String q = args.path("query").asText("").strip().toLowerCase(Locale.ROOT);
            return page(catalog.materials().stream().filter(m -> String.join(" ", m.code(), m.brand(), m.name(), m.supplier())
                    .toLowerCase(Locale.ROOT).contains(q)).toList(), args);
        }
        Material m = material(catalog, code);
        ObjectNode info = json.createObjectNode().put("code", code).put("supplier", m.supplier())
                .put("packSize", m.packSize()).put("unit", m.unit());
        return switch (name) {
            case "inventory" -> info.put("stockPacks", m.stock());
            case "purchase_quote" -> info.put("pricePerPack", m.price());
            default -> throw new IllegalArgumentException("未知工具");
        };
    }

    private static Map<String, Object> page(List<Material> rows, JsonNode args) {
        int offset = args.path("offset").asInt(0), limit = args.path("limit").asInt(20);
        return Map.of("total", rows.size(), "offset", offset, "items", rows.stream().skip(offset).limit(limit).toList());
    }

}
