package com.ruoyi.supply;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.domain.model.LoginUser;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.*;

import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SupplyMcpControllerTest {
    private static final String URL = "/supply/mcp";
    private final ObjectMapper json = new ObjectMapper();
    private final SupplyService service = mock(SupplyService.class);
    private MockMvc mvc;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.standaloneSetup(new SupplyMcpController(service, json)).build();
        var user = new SysUser();
        user.setUserName("supply-viewer");
        var login = new LoginUser();
        login.setUser(user);
        login.setDeptId(11L);
        login.setUserId(7L);
        login.setPermissions(Set.of("supply:view"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(login, null, List.of()));
        when(service.workspace(SupplyActor.current())).thenReturn(
                new Workspace("部门 11", List.of("VIEW"), true, 12, new SupplyCatalogs(json).sample()));
    }

    @AfterEach void clear() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequestBuilder request(String method, Map<String, ?> params) throws Exception {
        return post(URL).contentType(MediaType.APPLICATION_JSON).accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
                .content(json.writeValueAsBytes(Map.of("jsonrpc", "2.0", "id", "q1", "method", method, "params", params)));
    }

    @Test void initializesWithoutSessionAndListsOnlyReadTools() throws Exception {
        mvc.perform(request("initialize", Map.of("protocolVersion", "2025-11-25", "capabilities", Map.of(),
                        "clientInfo", Map.of("name", "sample", "version", "1.0"))))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("Mcp-Session-Id"))
                .andExpect(jsonPath("$.result.protocolVersion").value("2025-11-25"))
                .andExpect(jsonPath("$.result.capabilities.tools").isMap());
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}"))
                .andExpect(status().isAccepted()).andExpect(content().string(""));
        mvc.perform(request("ping", Map.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("q1")).andExpect(jsonPath("$.result").isEmpty());
        JsonNode tools = json.readTree(mvc.perform(request("tools/list", Map.of()).header("MCP-Protocol-Version", "2025-11-25"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).at("/result/tools");
        assertEquals(5, tools.size());
        for (JsonNode tool : tools) {
            assertTrue(tool.at("/annotations/readOnlyHint").asBoolean());
            assertFalse(tool.at("/inputSchema/additionalProperties").asBoolean());
        }
        mvc.perform(get(URL)).andExpect(status().isMethodNotAllowed()).andExpect(header().string("Allow", "POST"));
        verifyNoInteractions(service);
    }

    private JsonNode data(String tool, Map<String, ?> args) throws Exception {
        byte[] response = mvc.perform(request("tools/call", Map.of("name", tool, "arguments", args)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").value(false))
                .andReturn().getResponse().getContentAsByteArray();
        JsonNode result = json.readTree(response).path("result"), snapshot = result.path("structuredContent");
        assertEquals(snapshot, json.readTree(result.at("/content/0/text").asText()));
        assertTrue(snapshot.get("demo").asBoolean());
        assertEquals(12, snapshot.get("revision").asInt());
        assertTrue(snapshot.get("note").asText().contains("快照"));
        return snapshot.get("data");
    }

    @Test void allToolsUseAuthenticatedDepartmentSnapshotWithoutDraftOrMutation() throws Exception {
        var catalog = data("supplier_catalog", Map.of("query", "丰泽", "limit", 1));
        assertEquals(2, catalog.path("total").asInt());
        assertEquals(1, catalog.path("items").size());
        assertEquals(1200, data("inventory", Map.of("code", "MAT-002")).get("stockPacks").asInt());
        assertEquals(16, data("purchase_quote", Map.of("code", "MAT-002")).get("pricePerPack").asInt());
        assertEquals(4, data("impact", Map.of("code", "MAT-001")).get("dishes").size());
        var matches = data("candidate_search", Map.of("code", "MAT-001"));
        assertEquals(2, matches.get("total").asInt());
        assertEquals("MAT-004", matches.at("/items/0/code").asText());
        assertEquals("MAT-002", matches.at("/items/1/code").asText());
        verify(service, times(5)).workspace(SupplyActor.current());
        verifyNoMoreInteractions(service);
    }

    @Test void errorsDistinguishProtocolAndCatalogFailures() throws Exception {
        mvc.perform(request("changes/apply", Map.of())).andExpect(jsonPath("$.error.code").value(-32601));
        mvc.perform(request("tools/call", Map.of("name", "publish"))).andExpect(jsonPath("$.error.code").value(-32602));
        mvc.perform(request("tools/call", Map.of("name", "inventory", "arguments", Map.of("code", "MAT-001", "deptId", 42))))
                .andExpect(jsonPath("$.error.code").value(-32602));
        mvc.perform(request("tools/call", Map.of("name", "supplier_catalog", "arguments", Map.of("limit", 1000))))
                .andExpect(jsonPath("$.error.code").value(-32602));
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32700));
        verifyNoInteractions(service);
        mvc.perform(request("tools/call", Map.of("name", "inventory", "arguments", Map.of("code", "UNKNOWN"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").value(true));
        verify(service).workspace(SupplyActor.current());
    }

    @Test void enforcesIdentityOriginAndVersion() throws Exception {
        mvc.perform(request("tools/list", Map.of()).header("Origin", "https://other.invalid")).andExpect(status().isForbidden());
        mvc.perform(request("ping", Map.of()).header("MCP-Protocol-Version", "bad")).andExpect(status().isBadRequest());
        SecurityContextHolder.clearContext();
        mvc.perform(request("tools/list", Map.of())).andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test void discoveryAndCallsCheckPerRequestMetadata() throws Exception {
        String version = "2026-07-28";
        var meta = Map.of("io.modelcontextprotocol/protocolVersion", version,
                "io.modelcontextprotocol/clientInfo", Map.of("name", "client", "version", "1.0"),
                "io.modelcontextprotocol/clientCapabilities", Map.of());
        mvc.perform(request("server/discover", Map.of("_meta", meta)).header("MCP-Protocol-Version", version)
                        .header("Mcp-Method", "server/discover"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.supportedVersions[0]").value(version));
        var params = Map.of("_meta", meta, "name", "inventory", "arguments", Map.of("code", "MAT-002"));
        mvc.perform(request("tools/call", params).header("MCP-Protocol-Version", version)
                        .header("Mcp-Method", "tools/call").header("Mcp-Name", "impact"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error.code").value(-32001));
        mvc.perform(request("tools/call", params).header("MCP-Protocol-Version", version)
                        .header("Mcp-Method", "tools/call").header("Mcp-Name", "inventory"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.structuredContent.data.stockPacks").value(1200));
        mvc.perform(request("tools/call", Map.of("_meta", meta, "name", "inventory")).header("MCP-Protocol-Version", version)
                        .header("Mcp-Method", "tools/call").header("Mcp-Name", "inventory"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.isError").value(true));
        mvc.perform(request("tools/call", Map.of("_meta", meta, "name", "apply")).header("MCP-Protocol-Version", version)
                        .header("Mcp-Method", "tools/call").header("Mcp-Name", "apply"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.error.code").value(-32002));
        verify(service).workspace(SupplyActor.current());
    }
}
