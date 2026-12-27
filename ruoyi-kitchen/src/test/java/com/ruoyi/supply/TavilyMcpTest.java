package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

class TavilyMcpTest {
    final ObjectMapper mapper = new ObjectMapper();

    @Test void disabledServiceDoesNotAttemptNetwork() {
        assertEquals("UNCONFIGURED", new TavilyMcp(mapper, "", true, "http://127.0.0.1:1").search(List.of("原料")).status());
        assertEquals("UNCONFIGURED", new TavilyMcp(mapper, "key", false, "http://127.0.0.1:1").search(List.of("原料")).status());
    }

    @Test void localProxyReceivesRequestInsteadOfDirectConnection() throws Exception {
        HttpServer proxy = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var hits = new CopyOnWriteArrayList<String>();
        proxy.createContext("/", exchange -> {
            hits.add(exchange.getRequestURI().getHost());
            exchange.sendResponseHeaders(503, -1);
            exchange.close();
        });
        proxy.start();
        try {
            var result = new TavilyMcp(mapper, "test-secret", true, "http://example.invalid/mcp",
                    proxy.getAddress().getPort()).search(List.of("食品"));
            assertEquals(List.of("example.invalid"), hits);
            assertEquals("UNAVAILABLE", result.status());
            assertFalse(mapper.writeValueAsString(result).contains("test-secret"));
        } finally { proxy.stop(0); }
    }

    @Test void officialReferencesExcludeLookalikeDomainsAndUnsafeLinks() {
        assertTrue(TavilyMcp.official("https://www.samr.gov.cn/notice"));
        assertTrue(TavilyMcp.official("https://nhc.gov.cn/notice"));
        for (String url : List.of("javascript:alert(1)", "http://samr.gov.cn/a", "https://samr.gov.cn.evil.com/",
                "https://evil-samr.gov.cn/a", "https://samr.gov.cn@evil.com/a", "https://samr.gov.cn:8080/a"))
            assertFalse(TavilyMcp.official(url), url);
    }

    @Test void initializeDiscoverAndCallSupportJsonAndSseAndFilterSources() throws Exception {
        for (boolean sse : List.of(false, true)) {
            var methods = new CopyOnWriteArrayList<String>();
            var received = new CopyOnWriteArrayList<String>();
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/mcp", exchange -> {
                var request = mapper.readTree(exchange.getRequestBody());
                String method = request.path("method").asText(); methods.add(method);
                received.add(request.toString());
                if (method.equals("notifications/initialized")) { exchange.sendResponseHeaders(202, -1); exchange.close(); return; }
                Object result = switch (method) {
                    case "initialize" -> Map.of("protocolVersion", "2025-06-18");
                    case "tools/list" -> Map.of("tools", List.of(Map.of("name", "tavily_search")));
                    default -> Map.of("content", List.of(Map.of("type", "text", "text", mapper.writeValueAsString(Map.of("results", List.of(
                            Map.of("url", "https://www.samr.gov.cn/test", "title", "公告", "content", "须核对生产批次"),
                            Map.of("url", "https://www.samr.gov.cn.evil.com/test", "title", "冒用来源", "content", "不可采用")))))));
                };
                String json = mapper.writeValueAsString(Map.of("jsonrpc", "2.0", "id", request.path("id").asInt(), "result", result));
                String data = sse ? "event: message\ndata: " + json + "\n\n" : json;
                byte[] bytes = data.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", sse ? "text/event-stream" : "application/json");
                exchange.getResponseHeaders().set("Mcp-Session-Id", "test-session");
                exchange.sendResponseHeaders(200, bytes.length); exchange.getResponseBody().write(bytes); exchange.close();
            });
            server.start();
            try {
                var response = new TavilyMcp(mapper, "test-secret", true, "http://127.0.0.1:" + server.getAddress().getPort() + "/mcp")
                        .search(List.of("供应商A", "供应商B"));
                assertEquals("REFERENCES_FOUND", response.status());
                assertEquals(2, response.references().size());
                assertEquals("UNVERIFIED_LEAD", response.references().get(0).matchStatus());
                assertEquals("TARGET", response.references().get(1).side());
                assertEquals(List.of("initialize", "notifications/initialized", "tools/list", "tools/call", "tools/call"), methods);
                assertTrue(received.get(3).contains("include_domains"));
                assertFalse(mapper.writeValueAsString(response).contains("test-secret"));
            } finally { server.stop(0); }
        }
    }

    @Test void upstreamFailureIsUnavailableAndDoesNotExposeKey() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> { exchange.sendResponseHeaders(401, -1); exchange.close(); }); server.start();
        try {
            var response = new TavilyMcp(mapper, "test-secret", true, "http://127.0.0.1:" + server.getAddress().getPort()).search(List.of("原料"));
            assertEquals("UNAVAILABLE", response.status());
            assertFalse(mapper.writeValueAsString(response).contains("test-secret"));
            assertNotEquals("NO_RESULTS", response.status());
        } finally { server.stop(0); }
    }
}
