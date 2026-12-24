package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.domain.entity.RagDocument;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupplyBindingsTest {
    final SupplyActor ops = new SupplyActor(7, 11, "采购", "总部", List.of("EDIT","APPLY"));
    final SupplyActor viewer = new SupplyActor(7, 12, "研发", "总部", List.of("VIEW"));
    final SupplyEvidence evidence = mock(SupplyEvidence.class);
    final SupplyBindings.Selection input = new SupplyBindings.Selection(1, "MAT-001", 5L, "batch");
    final RagDocument doc = new RagDocument();
    SupplyBindings bindings;
    SupplyStore store;
    JdbcTemplate db;

    @BeforeEach void setup() {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var dir = "../ruoyi-admin/src/main/resources/db/migration/";
        new ResourceDatabasePopulator(new FileSystemResource(dir + "V20261223_01__supply_review.sql"),
                new FileSystemResource(dir + "V20261224_01__supply_spec_binding.sql")).execute(ds);
        db = new JdbcTemplate(ds);
        db.execute("CREATE TABLE rag_document (id BIGINT,user_id BIGINT,status INT,index_version VARCHAR(36))");
        db.update("INSERT INTO rag_document VALUES (5,11,1,'batch')");
        var json = new ObjectMapper();
        store = new SupplyStore(ds, json);
        store.save(ops, store.load(7, false), new SupplyCatalogs(json).sample(), true, null);
        bindings = new SupplyBindings(ds, store, evidence);
        doc.setIndexVersion("batch");
        doc.setContent("MAT-001 A 品牌 V1.0 规格");
        when(evidence.selected(5L,11L)).thenReturn(doc);
        when(evidence.selected(5L,12L)).thenThrow(new IllegalArgumentException("无权访问"));
    }

    @Test void privateToOwnerAndCurrentCatalogRound() {
        bindings.bind(ops, input, false);
        assertEquals("青禾调味食品", bindings.list(ops).get(0).supplier());
        assertTrue(bindings.list(viewer).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> bindings.bind(viewer, input, false));
        var snapshot = store.load(7, false);
        var m = snapshot.catalog().materials().get(0);
        assertThrows(IllegalArgumentException.class, () -> bindings.lookup(viewer, snapshot, m));
        assertThrows(IllegalArgumentException.class, () -> bindings.check(8,11,1,m,5L,"batch"));
        store.save(ops, snapshot, SupplyCatalogs.EMPTY, false, null);
        assertTrue(bindings.list(ops).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> bindings.bind(ops, input, false));
    }

    @Test void exactCodeAndSpecRequiredAndReindexInvalidatesBinding() {
        for (String body : List.of("MAT-0010 V1.0","MAT-001 V1.01","XMAT-001 V1.0","V1.0")) {
            doc.setContent(body);
            assertThrows(IllegalArgumentException.class, () -> bindings.bind(ops, input, false));
        }
        doc.setContent("MAT-001 V1.0");
        bindings.bind(ops, input, false);
        db.update("UPDATE rag_document SET index_version='new'");
        doc.setIndexVersion("new");
        assertTrue(bindings.list(ops).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> bindings.bind(ops, input, false));
        var material = store.load(7,false).catalog().materials().get(0);
        assertThrows(IllegalArgumentException.class, () -> bindings.check(7,11,1,material,5L,null));
        bindings.bind(ops, new SupplyBindings.Selection(1,"MAT-001",5L,"new"), false);
        assertThrows(IllegalArgumentException.class, () -> bindings.bind(ops, input, true));
        assertThrows(IllegalArgumentException.class, () -> bindings.check(7,11,1,material,5L,"batch"));
    }
}
