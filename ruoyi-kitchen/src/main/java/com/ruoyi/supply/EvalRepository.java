package com.ruoyi.supply;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import javax.sql.DataSource;
import java.util.*;
import static com.ruoyi.supply.EvalCase.require;
import static com.ruoyi.supply.SupplyEvalService.*;

@Repository
public class EvalRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;

    public EvalRepository(DataSource ds, ObjectMapper mapper) {
        this.db = new JdbcTemplate(ds);
        this.json = mapper;
    }

    private String pack(Object value) {
        try { return json.writeValueAsString(value); }
        catch (JsonProcessingException e) { throw new IllegalStateException("保存评测数据失败", e); }
    }

    private <T> T read(String value, Class<T> type) {
        try { return json.readValue(value, type); }
        catch (JsonProcessingException e) { throw new IllegalStateException("读取评测快照失败", e); }
    }

    List<Book> books(SupplyActor u) {
        return db.query("""
                SELECT d.*, COUNT(c.ordinal_no) AS size FROM sc_eval_dataset d
                LEFT JOIN sc_eval_case c ON c.dataset_id=d.id WHERE d.dept_id=? AND d.owner_id=?
                GROUP BY d.id ORDER BY d.updated_at DESC,d.id
                """, (r,n) -> new Book(r.getString("id"), r.getString("title"), r.getString("kind"),
                r.getInt("version_no"), r.getBoolean("locked"), r.getLong("revision"), r.getInt("size")),
                u.deptId(), u.id());
    }

    Dataset dataset(SupplyActor u, String id) {
        var book = books(u).stream().filter(b -> b.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("未找到当前账号的题库"));
        var cases = db.query("SELECT case_json FROM sc_eval_case WHERE dataset_id=? ORDER BY ordinal_no",
                (r,n) -> read(r.getString(1), EvalCase.class), id);
        return new Dataset(book, cases);
    }

    // 由服务层在同一个事务内先锁定部门目录，以串行检查留出集重复题和版本。
    void save(SupplyActor u, Book book, List<EvalCase> cases) {
        if (book.version() == 1) {
            db.update("""
                    INSERT INTO sc_eval_dataset(id,dept_id,owner_id,title,kind,version_no,locked,revision)
                    VALUES(?,?,?,?,?,1,0,?)
                    """, book.id(), u.deptId(), u.id(), book.name(), book.kind(), book.revision());
        } else {
            require(db.update("""
                    UPDATE sc_eval_dataset SET title=?,version_no=?,locked=?,revision=?,updated_at=CURRENT_TIMESTAMP
                    WHERE dept_id=? AND owner_id=? AND id=? AND version_no=? AND locked=0
                    """, book.name(), book.version(), book.locked(), book.revision(), u.deptId(), u.id(),
                    book.id(), book.version()-1) == 1, "题库已锁定或版本已变化，请刷新");
            db.update("DELETE FROM sc_eval_case WHERE dataset_id=?", book.id());
        }
        List<Object[]> rows = new ArrayList<>();
        for (int i=0; i<cases.size(); i++) rows.add(new Object[]{book.id(), i, pack(cases.get(i))});
        if (!rows.isEmpty()) db.batchUpdate("INSERT INTO sc_eval_case(dataset_id,ordinal_no,case_json) VALUES(?,?,?)", rows);
    }

    List<EvalCase> otherCases(SupplyActor u, String id, boolean holdout) {
        return db.query("""
                SELECT c.case_json FROM sc_eval_case c JOIN sc_eval_dataset d ON d.id=c.dataset_id
                WHERE d.dept_id=? AND d.owner_id=? AND d.id<>?
                """ + (holdout ? "" : " AND d.kind='HOLDOUT'"),
                (r,n) -> read(r.getString(1), EvalCase.class), u.deptId(), u.id(), id);
    }

    public record Task(String id, String created, String state, int completed, int total, Summary summary) {}
    public record Report(Task task, Plan plan, List<EvalGrade.Row> rows) {}

    String create(SupplyActor u, Plan plan) {
        String id = UUID.randomUUID().toString();
        db.update("""
                INSERT INTO sc_eval_task(id,dept_id,owner_id,snapshot_json,summary_json,total,state)
                VALUES(?,?,?,?,?,?,'READY')
                """, id, u.deptId(), u.id(), pack(plan), pack(plan.summary()), plan.checks().size());
        return id;
    }

    private Task task(java.sql.ResultSet r, int n) throws java.sql.SQLException {
        return new Task(r.getString("id"), r.getString("created_at"), r.getString("state"),
                r.getInt("completed"), r.getInt("total"), read(r.getString("summary_json"), Summary.class));
    }

    List<Task> history(SupplyActor u) {
        return db.query("""
                SELECT id,created_at,state,completed,total,summary_json FROM sc_eval_task
                WHERE dept_id=? AND owner_id=? ORDER BY created_at DESC,id DESC LIMIT 100
                """, this::task, u.deptId(), u.id());
    }

    @Transactional(readOnly = true)
    public Report report(SupplyActor u, String id) {
        var base = db.query("SELECT * FROM sc_eval_task WHERE id=? AND dept_id=? AND owner_id=?",
                (r,n) -> new Report(task(r,n), read(r.getString("snapshot_json"), Plan.class), List.of()),
                id, u.deptId(), u.id()).stream().findFirst().orElseThrow(() -> new IllegalArgumentException("未找到评测任务"));
        var rows = db.query("SELECT result_json FROM sc_eval_result WHERE task_id=? ORDER BY ordinal_no",
                (r,n) -> read(r.getString(1), EvalGrade.Row.class), id);
        return new Report(base.task(), base.plan(), rows);
    }

    // 领取一道题后立即释放数据库连接。超时或浏览器中断后，租约到期可重新领取。
    Plan claim(SupplyActor u, String id, int offset, String lease) {
        long now = System.currentTimeMillis();
        require(db.update("""
                UPDATE sc_eval_task SET lease_id=?,lease_until=? WHERE id=? AND dept_id=? AND owner_id=?
                AND state='READY' AND completed=? AND (lease_until IS NULL OR lease_until<?)
                """, lease, now+180000, id, u.deptId(), u.id(), offset, now) == 1,
                "任务进度有变化或正在运行，请刷新历史记录");
        return read(db.queryForObject("SELECT snapshot_json FROM sc_eval_task WHERE id=?", String.class, id), Plan.class);
    }

    @Transactional
    public void finish(String id, int offset, String lease, EvalGrade.Row row) {
        require(db.update("""
                UPDATE sc_eval_task SET lease_id=NULL,lease_until=NULL,
                state=CASE WHEN completed+1=total THEN 'DONE' ELSE 'READY' END, completed=completed+1
                WHERE id=? AND completed=? AND lease_id=? AND state='READY'
                """, id, offset, lease) == 1, "任务已停止或已由其他页面接管");
        db.update("INSERT INTO sc_eval_result(task_id,ordinal_no,result_json) VALUES(?,?,?)", id, offset, pack(row));
    }

    void release(String id, String lease) {
        db.update("UPDATE sc_eval_task SET lease_id=NULL,lease_until=NULL WHERE id=? AND lease_id=?", id, lease);
    }

    void stop(SupplyActor u, String id) {
        db.update("""
                UPDATE sc_eval_task SET state='STOPPED',lease_id=NULL,lease_until=NULL
                WHERE dept_id=? AND owner_id=? AND id=? AND state='READY'
                """, u.deptId(), u.id(), id);
    }
}
