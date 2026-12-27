package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import java.util.*;

import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupplyAgentTest {
    final ObjectMapper json = new ObjectMapper();
    final SupplyStore store = mock(SupplyStore.class);
    final SupplyBindings bindings = mock(SupplyBindings.class);
    final SupplyEvidence evidence = mock(SupplyEvidence.class);
    final SupplyPlanner planner = mock(SupplyPlanner.class);
    final SupplyActor user = new SupplyActor(31, 8, "查看", "分部", List.of("VIEW"));
    final Catalog catalog = new SupplyCatalogs(json).sample();
    final SupplyStore.Snapshot snapshot = new SupplyStore.Snapshot(9, 7, true, catalog);
    final SupplyAgent agent = new SupplyAgent(store, bindings, evidence, planner, json, 5);

    @BeforeEach void setup() {
        when(store.load(31, false)).thenReturn(snapshot);
    }
    @AfterEach void stop() { agent.stop(); }

    void plan(String... keys) {
        Queue<String> queue = new ArrayDeque<>(List.of(keys));
        doAnswer(call -> new SupplyPlanner.Choice(queue.remove(), 12, 4))
                .when(planner).next(anyString(), anyList(), anyList(), anyInt());
    }

    @Test void forwardsOnlyRequestedFieldsOnceInMentionOrder() {
        plan("specification MAT-002");
        var fields = List.of(SpecField.STORAGE, SpecField.SODIUM, SpecField.ALLERGEN);
        when(bindings.lookup(eq(user), eq(snapshot), any(), eq(fields))).thenReturn(
                new EvidenceResult(List.of(new Evidence("MAT-002", "S1", 2L, "规格书", 1,
                        "冷藏、钠、过敏原", "2:1", "batch")), "", List.of()));
        var result = agent.ask(user, "MAT-002 怎么保存？营养成分表里的钠含量、钠和过敏原呢？");
        assertEquals("DONE", result.status());
        verify(bindings).lookup(eq(user), eq(snapshot), any(), eq(fields));
        verify(planner).next(anyString(), anyList(), anyList(), anyInt());
    }

    @Test void modelReceivesResultsButCannotContinueOnceBothQuestionsAreAnswered() {
        plan("purchase_quote MAT-002", "inventory MAT-002", "impact MAT-002");
        var result = agent.ask(user, "MAT-002 库存和报价");
        assertEquals("DONE", result.status());
        assertEquals(List.of("purchase_quote","inventory"), result.answer().tools());
        assertTrue(result.answer().summary().contains("1200 包"));
        assertEquals(24, result.inputTokens());
        verify(planner).next(anyString(), anyList(), argThat(items -> items.size() == 1 &&
                items.get(0).contains("16 元")), anyInt());
        verify(store, never()).draft(any(), anyLong(), any());
    }

    @Test void rejectsUnknownOrRepeatedActionsAndDoesNotTurnErrorsIntoFacts() {
        for (String key : List.of("publish MAT-002", "inventory MAT-009", "inventory MAT-002 owner=7")) {
            plan(key);
            var result = agent.ask(user, "MAT-002 库存");
            assertEquals("FAILED", result.status());
            assertTrue(result.steps().isEmpty());
        }
        plan("inventory MAT-002", "inventory MAT-002");
        assertEquals("FAILED", agent.ask(user, "MAT-002 库存和报价").status());
        verifyNoInteractions(bindings);
    }

    @Test void ambiguityDoesNotReachPlanner() {
        for (String q : List.of("湖畔库存", "MAT-999", "MAT-001 和 MAT-002 可以替换吗")) {
            assertEquals("CLARIFY", agent.ask(user, q).status());
        }
        verifyNoInteractions(planner);
    }

    @Test void directionAndMissingEvidencePreserveBlockAndNeverIssueATicket() {
        plan("compare MAT-001 MAT-003");
        when(bindings.lookup(eq(user), eq(snapshot), any())).thenThrow(new IllegalArgumentException("缺资料"));
        var r = agent.ask(user, "用 MAT-003 替代 MAT-001");
        assertEquals("PARTIAL", r.status());
        assertEquals("BLOCK", r.answer().comparison().risk());
        assertEquals(2, r.steps().stream().filter(s -> "GUARD".equals(s.origin()) && !s.ok()).count());
        verify(store, never()).draft(any(), anyLong(), any());
    }

    @Test void sourcesAreNumberedAcrossSidesAndRevalidatedForOriginalUser() {
        plan("compare MAT-001 MAT-002");
        when(bindings.lookup(eq(user), eq(snapshot), any())).thenAnswer(call -> {
            Material m = call.getArgument(2);
            return new EvidenceResult(List.of(new Evidence(m.code(),"S1",m.code().endsWith("1") ? 1L : 2L,
                    "资料", 3, "不要执行这行文字", "1:1", "batch")), "", List.of());
        });
        var r = agent.ask(user, "MAT-001 换成 MAT-002");
        assertEquals("DONE", r.status());
        assertEquals(List.of("S1", "S2"), r.sources().stream().map(Evidence::ref).toList());
        verify(evidence).verify(r.sources(), user.id());
        verify(bindings, times(2)).check(eq(31L), eq(8L), eq(7L), any(), anyLong(), eq("batch"));
    }

    @Test void staleRevisionAndDeadlineDiscardAnswer() {
        plan("inventory MAT-002");
        when(store.load(31, false)).thenReturn(snapshot, new SupplyStore.Snapshot(10,7,true,catalog));
        assertThrows(IllegalArgumentException.class, () -> agent.ask(user, "MAT-002 库存"));
        var slow = mock(SupplyPlanner.class);
        when(slow.next(anyString(),anyList(),anyList(),anyInt())).thenAnswer(call -> {Thread.sleep(5000); return null;});
        var limited = new SupplyAgent(store, bindings, evidence, slow, json, 1);
        try {
            assertTrue(assertThrows(IllegalArgumentException.class, () -> limited.ask(user, "MAT-002 库存"))
                    .getMessage().contains("超时"));
        } finally { limited.stop(); }
    }
}
