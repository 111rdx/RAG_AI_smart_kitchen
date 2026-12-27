package com.ruoyi.supply;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import static com.ruoyi.supply.SupplyEvalService.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupplyEvalTest {
    final SupplyActor ops = new SupplyActor(7,11,"ops","总部",List.of("VIEW"));
    final SupplyActor other = new SupplyActor(7,12,"rd","总部",List.of("RD"));
    final ObjectMapper json = new ObjectMapper();
    final SupplyBindings bindings = mock(SupplyBindings.class);
    final SupplyPlanner planner = mock(SupplyPlanner.class);
    SupplyAgent agent;
    SupplyStore store;
    SupplyEvalService service;
    EvalRepository repo;
    TransactionTemplate tx;
    JdbcTemplate db;
    String stock = """
            [{"question":"查一下 MAT-002 当前库存","code":"MAT-002","tools":["inventory"],"stock":1200}]
            """;

    @BeforeEach void init() throws Exception {
        var ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:"+UUID.randomUUID()+";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var path = "../ruoyi-admin/src/main/resources/db/migration/";
        new ResourceDatabasePopulator(new FileSystemResource(path+"V20261223_01__supply_review.sql"),
                new FileSystemResource(path+"V20261225_01__supply_evaluation.sql")).execute(ds);
        db = new JdbcTemplate(ds);
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        store = new SupplyStore(ds,json);
        var catalogs = new SupplyCatalogs(json);
        store.save(ops,store.load(7,false),catalogs.sample(),true,null);
        repo = new EvalRepository(ds,json);
        when(planner.modelName()).thenReturn("chat");
        when(planner.forModel("chat")).thenReturn(planner);
        agent = new SupplyAgent(store,bindings,mock(SupplyEvidence.class),planner,json,10);
        service = new SupplyEvalService(store,bindings,agent,planner,repo,catalogs,"other");
    }

    @AfterEach void close() { agent.stop(); }

    Dataset create(String kind,String data) throws Exception {
        var edit = new Edit(null,"样例",kind,0,1,json.readTree(data));
        return tx.execute(s -> service.save(ops,edit));
    }

    @Test void holdoutAndIsolation() throws Exception {
        var b = create("HOLDOUT",stock).book();
        var request = new Request(b.id(),1,1,true,List.of(),0);
        assertThrows(IllegalArgumentException.class, () -> service.preview(ops,request));
        assertThrows(IllegalArgumentException.class, () -> create("CUSTOM",stock));
        assertThrows(IllegalArgumentException.class, () -> create("HOLDOUT","[{\"question\":\"库存有多少?\",\"clarify\":true}]"));
        assertThrows(IllegalArgumentException.class, () -> service.get(other,b.id()));
        tx.execute(s -> service.lock(ops,b.id(),1));
        assertThrows(IllegalArgumentException.class, () -> service.save(ops,new Edit(b.id(),"x","HOLDOUT",2,1,json.readTree(stock))));
        assertThrows(IllegalArgumentException.class, () -> service.save(ops,new Edit("builtin","x","CUSTOM",1,1,json.readTree(stock))));
        assertEquals(1, service.preview(ops,new Request(b.id(),2,1,true,List.of(),0)).checks().size());
    }

    @Test void snapshotIsolationAndClaim() throws Exception {
        var b = create("CUSTOM",stock).book();
        var r = service.start(ops,new Request(b.id(),1,1,true,List.of("chat"),0));
        String id = r.task().id();
        var edit = new Edit(b.id(),"更新","CUSTOM",1,1,json.readTree(stock.replace("1200","0")));
        tx.execute(s -> service.save(ops,edit));
        assertThrows(IllegalArgumentException.class, () -> service.save(ops,edit));
        assertThrows(IllegalArgumentException.class, () -> repo.report(other,id));
        assertThrows(IllegalArgumentException.class, () -> service.next(other,id,0));
        assertEquals("PASS",service.next(ops,id,0).status());
        assertThrows(IllegalArgumentException.class, () -> service.next(ops,id,0));
        when(planner.next(any(),any(),any(),anyInt())).thenReturn(new SupplyPlanner.Choice("inventory MAT-002",20,5));
        var row = service.next(ops,id,1);
        assertEquals(1,row.toolHits());
        assertEquals(1,row.argumentHits());
        assertEquals(20,row.input());
        assertEquals("PASS",row.status());
        assertEquals("DONE",repo.report(ops,id).task().state());
        assertEquals(1200,repo.report(ops,id).plan().cases().get(0).stock());
        assertEquals(2,repo.report(ops,id).rows().size());
        assertEquals(1,repo.history(ops).size());
        assertEquals(0,repo.history(other).size());
    }

    @Test void builtinRulesAndEnvironment() {
        var r = service.start(ops,new Request("builtin",1,1,true,List.of(),0));
        assertEquals(50,r.plan().cases().size());
        for(int i=0; i<50;i++) {
            var row = service.next(ops,r.task().id(),i);
            assertEquals(r.plan().cases().get(i).has("specification") ? "UNSUPPORTED" : i==17 ? "WRONG" : "PASS",row.status(), "题 "+i+" "+row.detail());
        }
        var fast = service.start(ops,new Request("builtin",1,1,false,List.of("chat"),5));
        assertEquals("ENV",fast.plan().checks().get(3).status());
        var before = store.load(ops.deptId(),false);
        store.save(ops,before,before.catalog(),true,null);
        assertEquals("ENV",service.next(ops,fast.task().id(),0).status());
        repo.stop(ops,fast.task().id());
        assertThrows(IllegalArgumentException.class, () -> service.next(ops,fast.task().id(),1));
        assertEquals("STOPPED",repo.report(ops,fast.task().id()).task().state());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM sc_substitution",Integer.class));
    }

    @Test void evidenceFailureAndMissingAreDistinct() {
        var data = service.get(ops,"builtin");
        var c = data.cases().get(8);
        var a = new SupplyAssistant.Answer("", List.of(), List.of(), null, null);
        for (String reason : List.of("缺少当前版本的个人规格书","没有有效规格书证据")) {
            var step = new SupplyAgent.Step("specification",c.code(),null,"MODEL",false,reason,7);
            var run = new SupplyAgent.Result("PARTIAL",1,a,List.of(step),List.of(),List.of(),7,10,4);
            var row = EvalGrade.grade(8,"chat",c,a,run,7);
            assertEquals(reason.startsWith("缺少") ? "PASS" : "RETRIEVAL_ERROR",row.status());
        }
        var m = SupplyTools.material(store.load(7,false).catalog(),"MAT-001");
        var binding = new SupplyBindings.Binding(m.code(),m.supplier(),m.specVersion(),22,"i1");
        when(bindings.list(ops)).thenReturn(List.of(binding));
        var r = service.start(ops,new Request("builtin",1,1,false,List.of("chat"),5));
        assertEquals("READY",r.plan().checks().get(3).status());
        var control = service.get(ops,"builtin").cases().get(1);
        var catalog = store.load(7,false).catalog();
        var answer = SupplyAssistant.ask(catalog,control.question());
        var trace = List.of(new SupplyAgent.Step("compare","MAT-001","MAT-002","GUARD",true,"",4));
        var docs = List.of(new SupplyTypes.Evidence("MAT-001","S1",22L,"a",1,"a","c","i1"),
                new SupplyTypes.Evidence("MAT-002","S2",23L,"b",1,"b","d","i1"));
        var run = new SupplyAgent.Result("DONE",1,answer,trace,docs,List.of(),4,10,4);
        var row = EvalGrade.grade(1,"chat",control,answer,run,4);
        assertTrue(row.bothSides());
        assertEquals(0,row.modelCalls());
        assertEquals("PASS",row.status());
        var wrong = EvalGrade.grade(5,"chat",data.cases().get(5),answer,run,4);
        assertTrue(wrong.falsePass());
        assertEquals("WRONG",wrong.status());
    }

    @Test void bookScopeAndLease() throws Exception {
        var b = create("CUSTOM",stock).book();
        var anotherDept = new SupplyActor(9,ops.id(),"ops","分部",ops.permissions());
        assertThrows(IllegalArgumentException.class, () -> service.get(anotherDept,b.id()));
        var r = service.start(ops,new Request(b.id(),1,1,true,List.of(),0));
        repo.claim(ops,r.task().id(),0,"first");
        assertThrows(IllegalArgumentException.class, () -> repo.claim(ops,r.task().id(),0,"second"));
        repo.stop(ops,r.task().id());
        var row = EvalGrade.skipped(0,"RULE",r.plan().cases().get(0),"ENV","目录变化",0);
        assertThrows(IllegalArgumentException.class, () -> repo.finish(r.task().id(),0,"first",row));
        assertTrue(repo.report(ops,r.task().id()).rows().isEmpty());
    }

    @Test void unreviewedQuestionsPersistButCannotBeScoredOrLocked() throws Exception {
        var b = create("HOLDOUT","""
                [{"question":"现货查一下，MAT-002 目前有多少包？","pending":true,"source":"采购.pdf · 第 1 页","reference":"1200 包"}]
                """).book();
        var data = service.get(ops,b.id());
        assertEquals("1200 包",data.cases().get(0).reference());
        assertEquals(data.cases(),service.parse(EvalExcel.parse(EvalExcel.export(data.cases()))));
        assertThrows(IllegalArgumentException.class,()->service.lock(ops,b.id(),1));
        assertThrows(IllegalArgumentException.class,()->service.start(ops,new Request(b.id(),1,1,true,List.of(),0)));
        var edit = new Edit(b.id(),b.name(),b.kind(),1,1,json.readTree(stock));
        tx.execute(s -> service.save(ops,edit));
        tx.execute(s -> service.lock(ops,b.id(),2));
        assertEquals(1,service.preview(ops,new Request(b.id(),3,1,true,List.of(),0)).checks().size());
    }

    @Test void importValidation() throws Exception {
        var cases = service.get(ops,"builtin").cases();
        assertEquals(cases,service.parse(EvalExcel.parse(EvalExcel.export(cases))));
        assertThrows(IllegalArgumentException.class, () -> create("CUSTOM",stock.replace("1200","1.2")));
        assertThrows(IllegalArgumentException.class, () -> create("CUSTOM",stock.replace("stock","answer")));
        assertThrows(IllegalArgumentException.class, () -> create("CUSTOM",stock.replace("1200","-1")));
        assertThrows(IllegalArgumentException.class, () -> service.preview(ops,new Request("builtin",1,1,false,List.of("absent"),5)));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named="supply.live",matches="true")
    void localModel() throws Exception {
        var local = new SupplyPlanner(json,"http://127.0.0.1:11439/api/chat","qwen3.5:2b");
        var live = new SupplyEvalService(store,bindings,agent,local,repo,new SupplyCatalogs(json),"qwen:1.8b-chat");
        var b = create("CUSTOM",stock).book();
        var task = live.start(ops,new Request(b.id(),1,1,true,List.of("qwen3.5:2b","qwen:1.8b-chat"),0)).task();
        for(int i=0; i<3; i++) {
            var row=live.next(ops,task.id(),i);
            System.out.println("Live eval "+row.mode()+" "+row.status()+" tokens="+(row.input()+row.output()));
            assertNotEquals("MODEL_ERROR",row.status());
        }
        assertFalse(live.propose(ops,new Proposal("qwen3.5:2b",List.of("MAT-002"),2)).isEmpty());
    }

    @Test void modelErrorAndWrongAnswer() throws Exception {
        var b = create("REGRESSION",stock.replace("1200","0")).book();
        var task = service.start(ops,new Request(b.id(),1,1,true,List.of("chat"),0)).task();
        assertEquals("WRONG",service.next(ops,task.id(),0).status());
        when(planner.next(any(),any(),any(),anyInt())).thenThrow(new IllegalStateException());
        assertEquals("MODEL_ERROR",service.next(ops,task.id(),1).status());
    }
}
