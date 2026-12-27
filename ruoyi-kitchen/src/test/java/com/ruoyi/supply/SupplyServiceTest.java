package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.ruoyi.supply.SupplyTypes.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupplyServiceTest {
    private final SupplyActor ops = new SupplyActor(7, 11, "采购甲", "总部", List.of("EDIT","APPLY","PURCHASE","RD","PUBLISH"));
    private final SupplyActor rd = new SupplyActor(7, 12, "研发乙", "总部", List.of("RD"));
    private final SupplyActor other = new SupplyActor(8, 13, "采购丙", "分部", ops.permissions());
    private final SupplyActor viewer = new SupplyActor(7, 14, "门店", "总部", List.of("VIEW"));
    private final Decision approve = new Decision("APPROVE", "复核完成", "PURCHASE", true);
    private final Decision approveRd = new Decision("APPROVE", "复核完成", "RD", true);
    private final Decision publish = new Decision("PUBLISH", "", "APPROVED", true);
    private final SupplyEvidence evidence = mock(SupplyEvidence.class);
    private SupplyService service;
    private JdbcTemplate db;
    private TransactionTemplate tx;

    @BeforeEach void setup() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var schema = new FileSystemResource("../ruoyi-admin/src/main/resources/db/migration/V20261223_01__supply_review.sql");
        new ResourceDatabasePopulator(schema).execute(ds);
        db = new JdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        var json = new ObjectMapper();
        service = new SupplyService(new SupplyStore(ds, json), new SupplyCatalogs(json), evidence, mock(SupplyBindings.class),
                new SupplySafety(evidence, new TavilyMcp(json, "", false, "http://127.0.0.1:1"), new NoticeDigest(null, null, null, "", "")));
        when(evidence.collect(any(), any(), anyLong())).thenReturn(new EvidenceResult(List.of(
                new Evidence("SOURCE","S1",1L,"A",1,"a","1:1","v1"),
                new Evidence("TARGET","S2",2L,"B",1,"b","2:1","v1")), "", List.of()));
        service.demo(ops, true);
    }

    @Test void noTicketWithoutBothSides() {
        when(evidence.collect(any(), any(), anyLong())).thenReturn(new EvidenceResult(List.of(), "", List.of()));
        assertNull(report().ticket());
    }

    private Report report() {
        return service.analyze(ops, new AnalyzeRequest("MAT-001", "MAT-002", null, null, false));
    }

    private long approved() {
        long id = service.apply(ops, report().ticket(), "供应商断供", true).id();
        assertEquals("RD", service.decide(ops, id, approve).status());
        assertEquals("APPROVED", service.decide(rd, id, approveRd).status());
        return id;
    }

    @Test void rolesAndTwoDifferentReviewersAreEnforced() {
        Report report = report();
        assertThrows(IllegalArgumentException.class, () -> service.apply(other, report.ticket(), ""));
        assertThrows(ServiceException.class, () -> service.apply(viewer, report.ticket(), ""));
        Change submitted = service.apply(ops, report.ticket(), "停供", true);
        assertThrows(IllegalArgumentException.class, () -> service.apply(ops, report.ticket(), ""));
        assertTrue(service.list(other).isEmpty());
        assertTrue(service.list(viewer).isEmpty());
        assertTrue(service.workspace(other).catalog().recipes().isEmpty());
        assertEquals(1, service.list(rd).size());
        assertThrows(ServiceException.class, () -> service.decide(rd, submitted.id(), approve));
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, submitted.id(), publish));
        service.decide(ops, submitted.id(), approve);
        assertThrows(IllegalArgumentException.class, () -> service.decide(rd, submitted.id(), approve));
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, submitted.id(), approveRd));
        service.decide(rd, submitted.id(), approveRd);
        assertThrows(ServiceException.class, () -> service.decide(rd, submitted.id(), publish));
        var done = tx.execute(s -> service.decide(ops, submitted.id(), publish));
        assertEquals("PUBLISHED", done.status());
        assertNull(done.report().ticket());
        assertEquals(4, done.history().size());
        List<Recipe> after = service.workspace(ops).catalog().recipes();
        assertEquals(List.of(2, 2, 1), after.stream().limit(3).map(Recipe::version).toList());
        assertEquals("MAT-002", after.get(0).items().get(0).code());
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, submitted.id(), publish));
        assertEquals(2, db.queryForObject("SELECT COUNT(*) FROM sc_catalog_version", Integer.class));
    }

    @Test void publicationAndAuditShareATransaction() {
        long id = approved();
        db.execute("ALTER TABLE sc_approval_record ADD CONSTRAINT fail_on_publish CHECK(action_name<>'PUBLISH')");
        assertThrows(org.springframework.dao.DataAccessException.class,
                () -> tx.execute(s -> service.decide(ops, id, publish)));
        assertEquals(1, service.workspace(ops).revision());
        assertEquals("APPROVED", service.list(ops).get(0).status());
        assertEquals(3, service.list(ops).get(0).history().size());
    }

    @Test void staleSnapshotCanOnlyBeReturnedAndEntriesCannotBeSilentlyOverwritten() {
        long id = approved();
        Workspace w = service.workspace(ops);
        var recipes = new ArrayList<>(w.catalog().recipes());
        Recipe first = recipes.get(0);
        recipes.set(0, new Recipe(first.code(), "改名", first.type(), 2, first.items(), first.stores()));
        service.edit(ops, w.revision(), new Catalog(w.catalog().materials(), recipes));
        assertThrows(IllegalArgumentException.class, () -> service.edit(ops, w.revision(), w.catalog()));
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, id, publish));
        assertEquals("REJECTED", service.decide(ops, id, new Decision("REJECT", "过期", "APPROVED")).status());
        recipes.remove(0);
        assertThrows(IllegalArgumentException.class, () -> service.edit(ops, 2, new Catalog(w.catalog().materials(), recipes)));
        assertThrows(IllegalArgumentException.class, () -> service.demo(ops, true));
    }

    @Test void duplicatePublicationAndDocumentChangesDoNotSlipThrough() {
        long first = approved(), second = approved();
        doThrow(new IllegalArgumentException("资料过期")).when(evidence).verify(any(), eq(ops.id()));
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, first, publish));
        doNothing().when(evidence).verify(any(), eq(ops.id()));
        service.decide(ops, first, publish);
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, second, publish));
    }

    @Test void hardStopsHaveNoTicketAndExpiredDraftsAreRemoved() {
        var blocked = service.analyze(ops, new AnalyzeRequest("MAT-001","MAT-003",null,null,false));
        assertNull(blocked.ticket());
        var prior = report();
        db.update("UPDATE sc_substitution SET created_at='2001-01-01 00:00:00'");
        assertThrows(IllegalArgumentException.class, () -> service.apply(ops, prior.ticket(), ""));
        service.expire();
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM sc_substitution", Integer.class));
        long id = approved();
        service.demo(ops, false);
        assertTrue(service.list(ops).isEmpty());
        assertFalse(service.workspace(ops).demo());
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, id, publish));
    }

    @Test void safetyAcknowledgementIsRequiredOnServerAndPreservedInSnapshotAndAudit() {
        Report report = report();
        assertEquals("NEEDS_REVIEW", report.safety().status());
        assertEquals("NOT_REQUESTED", report.safety().externalStatus());
        assertThrows(IllegalArgumentException.class, () -> service.apply(ops, report.ticket(), "未确认"));
        Change change = service.apply(ops, report.ticket(), "复核资料缺口", true);
        assertNotNull(change.report().safety());
        assertNull(change.report().ticket());
        assertTrue(change.history().get(0).comment().contains("安全复核确认"));
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, change.id(),
                new Decision("APPROVE", "审核", "PURCHASE", false)));
        assertEquals("RD", service.decide(ops, change.id(), approve).status());
        assertThrows(IllegalArgumentException.class, () -> service.decide(rd, change.id(),
                new Decision("APPROVE", "审核", "RD", false)));
        service.decide(rd, change.id(), approveRd);
        assertThrows(IllegalArgumentException.class, () -> service.decide(ops, change.id(),
                new Decision("PUBLISH", "", "APPROVED", false)));
        var done = service.decide(ops, change.id(), publish);
        assertEquals(report.safety(), done.report().safety());
        assertTrue(done.history().stream().allMatch(a -> a.comment().contains("安全复核确认")));
    }
}
