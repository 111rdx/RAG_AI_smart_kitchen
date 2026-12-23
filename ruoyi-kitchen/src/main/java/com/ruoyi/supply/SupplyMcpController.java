package com.ruoyi.supply;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ruoyi.common.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.cors.CorsUtils;

import java.util.*;
import java.util.regex.Pattern;

import static com.ruoyi.supply.SupplyTypes.*;

/** 无会话 MCP，使用现有后台身份。仅开放目录快照查询，不调用会写入申请草稿的 analyze 服务。 */
@RestController
@RequestMapping("/supply/mcp")
@RequiredArgsConstructor
public class SupplyMcpController {
    private static final String LEGACY = "2025-11-25", STATELESS = "2026-07-28";
    private static final List<String> VERSIONS = List.of(STATELESS, LEGACY, "2025-06-18");
    private static final Map<String, String> SERVER = Map.of("name", "kitchen-supply", "version", "1.0.0");
    private static final Map<String, Object> CAPABILITIES = Map.of("tools", Map.of());
    private static final String NOTE = "仅查询当前部门的目录快照。库存和报价未经外部系统实时确认，候选需人工审批。";
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9_-]{1,40}$");
    private static final List<Tool> TOOLS = List.of(
            new Tool("supplier_catalog", "按供应商、品牌、原料名称或编码查询目录，可省略 query 浏览。", false, true),
            new Tool("inventory", "查询指定原料的库存包数。", true, false),
            new Tool("purchase_quote", "查询指定原料的每包报价与包装规格。", true, false),
            new Tool("impact", "追踪指定原料影响的半成品、菜品、门店和完整路径。", true, false),
            new Tool("candidate_search", "为指定原料筛选同类、同单位且无阻断项的候选，按风险与单位成本排序。", true, true));

    private final SupplyService service;
    private final ObjectMapper json;

    private record Tool(String name, String description, boolean byCode, boolean paged) {
        Map<String, Object> properties() {
            Map<String, Object> fields = new LinkedHashMap<>();
            if (byCode) fields.put("code", Map.of("type", "string", "pattern", CODE.pattern(), "description", "原料编码"));
            else fields.put("query", Map.of("type", "string", "maxLength", 100));
            if (paged) {
                fields.put("offset", Map.of("type", "integer", "minimum", 0, "maximum", 5000, "default", 0));
                fields.put("limit", Map.of("type", "integer", "minimum", 1, "maximum", 50, "default", 20));
            }
            return fields;
        }

        Map<String, Object> descriptor() {
            return Map.of("name", name, "description", description + NOTE,
                    "inputSchema", Map.of("type", "object", "properties", properties(),
                            "required", byCode ? List.of("code") : List.of(), "additionalProperties", false),
                    "annotations", Map.of("readOnlyHint", true, "openWorldHint", false));
        }

        boolean valid(JsonNode args) {
            if (!args.isObject()) return false;
            var fields = properties();
            for (var names = args.fieldNames(); names.hasNext();) if (!fields.containsKey(names.next())) return false;
            if (byCode && (!args.path("code").isTextual() || !CODE.matcher(args.get("code").textValue()).matches())) return false;
            if (args.has("query") && (!args.get("query").isTextual() || args.get("query").textValue().length() > 100)) return false;
            return inRange(args.get("offset"), 0, 5000) && inRange(args.get("limit"), 1, 50);
        }

        private boolean inRange(JsonNode n, int min, int max) {
            return n == null || n.isIntegralNumber() && n.canConvertToInt() && n.intValue() >= min && n.intValue() <= max;
        }
    }

    // 此服务没有服务器推送，客户端的独立 GET 流返回 405。
    @GetMapping
    public ResponseEntity<Void> get(HttpServletRequest request) {
        if (foreignOrigin(request)) return ResponseEntity.status(403).build();
        return ResponseEntity.status(405).allow(HttpMethod.POST).build();
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> post(@RequestBody JsonNode rpc, HttpServletRequest request) {
        if (foreignOrigin(request)) return ResponseEntity.status(403).build();
        SupplyActor actor;
        try {
            actor = SupplyActor.current();
        } catch (ServiceException denied) {
            return ResponseEntity.status(Integer.valueOf(401).equals(denied.getCode()) ? 401 : 403).build();
        }
        JsonNode id = rpc.get("id"), params = rpc.path("params");
        if (!"2.0".equals(rpc.path("jsonrpc").textValue()) || !rpc.path("method").isTextual()
                || id != null && !id.isIntegralNumber() && !id.isTextual()) {
            return error(400, null, -32600, "无效的 JSON-RPC 请求");
        }
        String method = rpc.get("method").textValue();
        String version = request.getHeader("MCP-Protocol-Version");
        String declared = params.at("/_meta/io.modelcontextprotocol~1protocolVersion").textValue();
        // 2026-07-28 从每次请求的元数据发现协议；旧客户端仍使用 initialize 协商。
        boolean modern = STATELESS.equals(version) || STATELESS.equals(declared);
        if (modern && (!STATELESS.equals(declared) || !STATELESS.equals(version)
                || !method.equals(request.getHeader("Mcp-Method"))
                || "tools/call".equals(method) && !Objects.equals(params.path("name").textValue(), request.getHeader("Mcp-Name")))) {
            return error(400, id, -32001, "MCP 请求头与消息不一致");
        }
        if (version != null && !VERSIONS.contains(version) || declared != null && !VERSIONS.contains(declared)) {
            return error(400, id, -32004, "不支持该协议版本");
        }
        if (id == null) {
            return !modern && method.startsWith("notifications/") ? ResponseEntity.accepted().build()
                    : error(400, null, -32600, "请求缺少 id");
        }
        if (!params.isMissingNode() && !params.isObject()) return error(200, id, -32602, "params 应为对象");
        Object result;
        switch (method) {
            case "initialize" -> {
                String preferred = params.path("protocolVersion").textValue();
                if (modern || preferred == null) return error(200, id, -32602, "初始化参数无效");
                result = Map.of("protocolVersion", "2025-06-18".equals(preferred) ? preferred : LEGACY,
                        "serverInfo", SERVER, "capabilities", CAPABILITIES, "instructions", NOTE);
            }
            case "server/discover" -> result = Map.of("supportedVersions", VERSIONS, "serverInfo", SERVER,
                    "capabilities", CAPABILITIES, "instructions", NOTE);
            case "ping" -> result = Map.of();
            case "tools/list" -> result = Map.of("tools", TOOLS.stream().map(Tool::descriptor).toList());
            case "tools/call" -> {
                String name = params.path("name").textValue();
                Tool tool = TOOLS.stream().filter(t -> t.name.equals(name)).findFirst().orElse(null);
                if (tool == null) return error(200, id, modern ? -32002 : -32602, "未知工具");
                JsonNode args = params.has("arguments") ? params.get("arguments") : json.createObjectNode();
                if (!tool.valid(args)) {
                    if (!modern) return error(200, id, -32602, "工具参数与输入定义不符");
                    result = Map.of("isError", true, "content", text("工具参数与输入定义不符"));
                    break;
                }
                try {
                    Workspace snapshot = service.workspace(actor);
                    JsonNode data = json.valueToTree(Map.of("revision", snapshot.revision(), "demo", snapshot.demo(),
                            "note", NOTE, "data", query(name, snapshot.catalog(), args)));
                    result = Map.of("structuredContent", data, "content", text(data.toString()), "isError", false);
                } catch (IllegalArgumentException invalid) {
                    result = Map.of("isError", true, "content", text(invalid.getMessage()));
                } catch (RuntimeException unavailable) {
                    return error(200, id, -32603, "无法读取当前部门目录");
                }
            }
            default -> { return error(200, id, -32601, "不支持该方法"); }
        }
        return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", result));
    }

    private boolean foreignOrigin(HttpServletRequest request) {
        try {
            return CorsUtils.isCorsRequest(request);
        } catch (IllegalArgumentException invalid) {
            return true;
        }
    }

    private Object query(String name, Catalog catalog, JsonNode args) {
        String code = args.path("code").textValue();
        if ("impact".equals(name)) return SupplyAnalyzer.impact(catalog, code);
        if ("candidate_search".equals(name)) return page(SupplyAnalyzer.candidates(catalog, code), args);
        if ("supplier_catalog".equals(name)) {
            String q = args.path("query").asText("").strip().toLowerCase(Locale.ROOT);
            return page(catalog.materials().stream().filter(m -> String.join(" ", m.code(), m.brand(), m.name(), m.supplier())
                    .toLowerCase(Locale.ROOT).contains(q)).toList(), args);
        }
        Material m = catalog.materials().stream().filter(row -> row.code().equals(code)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("当前目录没有该原料"));
        ObjectNode info = json.createObjectNode().put("code", code).put("supplier", m.supplier())
                .put("packSize", m.packSize()).put("unit", m.unit());
        return switch (name) {
            case "inventory" -> info.put("stockPacks", m.stock());
            case "purchase_quote" -> info.put("pricePerPack", m.price());
            default -> throw new IllegalArgumentException("未知工具");
        };
    }

    private Map<String, Object> page(List<Material> rows, JsonNode args) {
        int offset = args.path("offset").asInt(0), limit = args.path("limit").asInt(20);
        return Map.of("total", rows.size(), "offset", offset, "items", rows.stream().skip(offset).limit(limit).toList());
    }

    private List<?> text(String value) {
        return List.of(Map.of("type", "text", "text", value));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> invalidJson() {
        return error(400, null, -32700, "无法解析 JSON");
    }

    private ResponseEntity<?> error(int status, JsonNode id, int code, String message) {
        ObjectNode envelope = json.createObjectNode().put("jsonrpc", "2.0");
        envelope.set("id", id);
        ObjectNode error = envelope.putObject("error").put("code", code).put("message", message);
        if (code == -32004) error.putObject("data").set("supportedVersions", json.valueToTree(VERSIONS));
        return ResponseEntity.status(status).body(envelope);
    }
}
