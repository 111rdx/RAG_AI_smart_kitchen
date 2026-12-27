package com.ruoyi.supply;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** 仅调用 Tavily 搜索工具。不执行网页指令，不开放任意 URL 抓取或工具执行。 */
@Component
public class TavilyMcp {
    static final List<String> DOMAINS = List.of("samr.gov.cn", "nhc.gov.cn", "customs.gov.cn");
    private final ObjectMapper json;
    private final String key;
    private final String endpoint;
    private final boolean enabled;
    private final HttpClient http;

    public TavilyMcp(ObjectMapper json, String key, boolean enabled, String endpoint) {
        this(json, key, enabled, endpoint, 0);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public TavilyMcp(ObjectMapper json, @Value("${supply.safety.tavily-api-key:}") String key,
                     @Value("${supply.safety.enabled:false}") boolean enabled,
                     @Value("${supply.safety.mcp-url:https://mcp.tavily.com/mcp/}") String endpoint,
                     @Value("${SUPPLY_SAFETY_LOCAL_PROXY_PORT:0}") int localProxyPort) {
        var builder = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5));
        if (localProxyPort != 0)
            builder.proxy(ProxySelector.of(new InetSocketAddress("127.0.0.1", localProxyPort)));
        this.http = builder.build();
        this.json = json;
        this.key = key;
        this.enabled = enabled;
        this.endpoint = endpoint;
    }

    public boolean configured() { return enabled && key != null && !key.isBlank(); }

    public record Reference(String side, String title, String url, String publishedAt, String retrievedAt,
                            String excerpt, String publisherHost, String matchStatus) {}
    public record Search(String status, List<Reference> references, List<String> warnings, NoticeDigest.Summary summary) {
        public Search(String status, List<Reference> references, List<String> warnings) {
            this(status, references, warnings, null);
        }
    }

    public Search search(List<String> queries) {
        if (!configured()) return new Search("UNCONFIGURED", List.of(), List.of("外部公告检索未配置，未核查公开公告。"));
        long deadline = System.nanoTime() + Duration.ofSeconds(35).toNanos();
        List<Reference> refs = new ArrayList<>();
        try {
            var session = new Session(deadline);
            JsonNode init = session.call(1, "initialize", Map.of("protocolVersion", "2025-06-18",
                    "capabilities", Map.of(), "clientInfo", Map.of("name", "supply-safety", "version", "1.0.0")));
            session.version = init.path("protocolVersion").asText();
            if (!Set.of("2025-06-18", "2025-11-25").contains(session.version)) throw new IllegalStateException();
            session.notifyInitialized();
            JsonNode tools = session.call(2, "tools/list", Map.of()).path("tools");
            boolean supported = false;
            for (JsonNode tool : tools) if ("tavily_search".equals(tool.path("name").asText())) supported = true;
            if (!supported) throw new IllegalStateException();
            for (int i = 0; i < queries.size(); i++) {
                JsonNode reply = session.call(3 + i, "tools/call", Map.of("name", "tavily_search", "arguments",
                        Map.of("query", queries.get(i), "max_results", 5, "search_depth", "basic",
                                "include_domains", DOMAINS, "include_raw_content", false)));
                if (reply.path("isError").asBoolean()) throw new IllegalStateException();
                JsonNode results = searchResults(reply);
                for (JsonNode r : results) {
                    String url = r.path("url").asText("");
                    if (!official(url)) continue;
                    String host = URI.create(url).getHost().toLowerCase(Locale.ROOT);
                    refs.add(new Reference(i == 0 ? "SOURCE" : "TARGET", limit(r.path("title").asText("公开资料"), 300),
                            url, limit(r.path("published_date").asText("未提供，需打开原文核对"), 100),
                            Instant.now().toString(), limit(r.path("content").asText(""), 1800), host,
                            "UNVERIFIED_LEAD"));
                }
            }
            return new Search(refs.isEmpty() ? "NO_RESULTS" : "REFERENCES_FOUND", List.copyOf(refs),
                    List.of(refs.isEmpty() ? "未检索到允许来源的相关公开资料，不表示没有风险。"
                            : "返回的是待人工匹配的公开资料线索，尚未确认涉及本供应商、产品或实际批次。"));
        } catch (NetworkFailure failure) {
            return new Search("UNAVAILABLE", List.copyOf(refs), List.of(failure.getMessage()));
        } catch (RuntimeException unavailable) {
            // 上游异常可能包含带密钥的 URI，不记录或返回该异常正文。
            return new Search("UNAVAILABLE", List.copyOf(refs), List.of("外部公告检索未完成，请检查服务配置、额度或网络，不能按无风险处理。"));
        }
    }

    private JsonNode searchResults(JsonNode tool) {
        JsonNode data = tool.path("structuredContent");
        if (data.path("results").isArray()) return data.path("results");
        for (JsonNode part : tool.path("content")) {
            if (!"text".equals(part.path("type").asText())) continue;
            try {
                data = json.readTree(part.path("text").asText());
                if (data != null && data.path("results").isArray()) return data.path("results");
            } catch (Exception invalid) { /* 非结构化内容不能作为“无结果” */ }
        }
        throw new IllegalStateException();
    }

    static boolean official(String value) {
        try {
            URI uri = URI.create(value);
            String host = uri.getHost();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || uri.getRawUserInfo() != null
                    || uri.getPort() != -1 && uri.getPort() != 443 || value.length() > 2000) return false;
            String name = host.toLowerCase(Locale.ROOT);
            return DOMAINS.stream().anyMatch(d -> name.equals(d) || name.endsWith("." + d));
        } catch (IllegalArgumentException invalid) { return false; }
    }

    private static String limit(String text, int max) { return text.substring(0, Math.min(text.length(), max)); }

    private static final class NetworkFailure extends RuntimeException {
        NetworkFailure(String hint) { super(hint); }
    }

    private final class Session {
        final long deadline;
        String sessionId;
        String version;
        Session(long deadline) { this.deadline = deadline; }

        JsonNode call(int id, String method, Map<String, ?> params) {
            JsonNode envelope = send(Map.of("jsonrpc", "2.0", "id", id, "method", method, "params", params), false);
            if (!"2.0".equals(envelope.path("jsonrpc").asText()) || envelope.path("id").asInt(-1) != id
                    || envelope.has("error") || !envelope.has("result")) throw new IllegalStateException();
            return envelope.get("result");
        }

        void notifyInitialized() { send(Map.of("jsonrpc", "2.0", "method", "notifications/initialized"), true); }

        JsonNode send(Map<String, ?> message, boolean notification) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw new IllegalStateException();
            try {
                String url = endpoint + (endpoint.contains("?") ? "&" : "?") + "tavilyApiKey="
                        + URLEncoder.encode(key, StandardCharsets.UTF_8);
                HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofNanos(Math.min(remaining, Duration.ofSeconds(15).toNanos())))
                        .header("Content-Type", "application/json").header("Accept", "application/json, text/event-stream");
                if (sessionId != null) b.header("Mcp-Session-Id", sessionId);
                if (version != null) b.header("MCP-Protocol-Version", version);
                HttpResponse<String> response = http.send(b.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(message))).build(),
                        HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() / 100 != 2 || response.body().length() > 2_000_000) throw new IllegalStateException();
                sessionId = response.headers().firstValue("Mcp-Session-Id").orElse(sessionId);
                if (notification) return json.createObjectNode();
                String body = response.body();
                if (response.headers().firstValue("Content-Type").orElse("").contains("text/event-stream")) {
                    for (String block : body.split("\\r?\\n\\r?\\n")) {
                        StringBuilder data = new StringBuilder();
                        for (String line : block.split("\\r?\\n")) if (line.startsWith("data:"))
                            data.append(line.substring(5).stripLeading()).append('\n');
                        if (data.isEmpty()) continue;
                        JsonNode candidate = json.readTree(data.toString());
                        if (candidate != null && candidate.has("id")
                                && candidate.path("id").asInt(-1) == ((Number) message.get("id")).intValue()) return candidate;
                    }
                    throw new IllegalStateException();
                }
                return json.readTree(body);
            } catch (InterruptedException cancelled) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("外部检索已中断");
            } catch (java.io.IOException network) {
                throw new NetworkFailure("无法连接 Tavily 或读取响应，请检查网络和本机代理。公告检索未完成，不能按无风险处理。");
            } catch (Exception unavailable) { throw new IllegalStateException("外部检索不可用"); }
        }
    }
}
