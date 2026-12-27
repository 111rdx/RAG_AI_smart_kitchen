package com.ruoyi.supply;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.ruoyi.supply.SupplyTypes.*;

@Repository
public class SupplyStore {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public SupplyStore(DataSource source, ObjectMapper json) {
        this.db = new JdbcTemplate(source);
        this.json = json;
    }

    record Snapshot(long revision, long start, boolean demo, Catalog catalog) {}
    record Request(long id, long revision, String status, long owner, String applicant, Long purchaseId,
                   LocalDateTime created, LocalDateTime submitted, Report report) {}

    private String pack(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("无法保存供应链快照", e);
        }
    }

    private <T> T unpack(String value, Class<T> type) {
        try {
            return json.readValue(value, type);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("供应链快照格式异常", e);
        }
    }

    // 写入顺序始终为先锁部门，再锁单据。同一部门编辑目录和发布互斥。
    Snapshot load(long dept, boolean lock) {
        var rows = db.query("""
                SELECT w.revision,w.start_revision,w.is_demo,v.catalog_json FROM sc_workspace w
                JOIN sc_catalog_version v ON v.dept_id=w.dept_id AND v.revision=w.revision
                WHERE w.dept_id=?
                """ + (lock ? " FOR UPDATE" : ""), (rs, i) -> new Snapshot(rs.getLong(1), rs.getLong(2),
                rs.getBoolean(3), unpack(rs.getString(4), Catalog.class)), dept);
        return rows.isEmpty() ? new Snapshot(0, 0, false, SupplyCatalogs.EMPTY) : rows.get(0);
    }

    Snapshot save(SupplyActor user, Snapshot old, Catalog catalog, boolean demo, Long changeId) {
        long revision = old.revision() + 1;
        long start = old.revision() == 0 || demo != old.demo() ? revision : old.start();
        try {
            if (old.revision() == 0) {
                db.update("INSERT INTO sc_workspace(dept_id,revision,start_revision,is_demo) VALUES(?,?,?,?)",
                        user.deptId(), revision, start, demo);
            } else if (db.update("UPDATE sc_workspace SET revision=?,start_revision=?,is_demo=? WHERE dept_id=? AND revision=?",
                    revision, start, demo, user.deptId(), old.revision()) != 1) {
                throw new IllegalArgumentException("目录已更新，请刷新重试");
            }
            db.update("""
                    INSERT INTO sc_catalog_version(dept_id,revision,catalog_json,operator_id,change_id,created_at)
                    VALUES(?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, user.deptId(), revision, pack(catalog), user.id(), changeId);
        } catch (DuplicateKeyException conflict) {
            throw new IllegalArgumentException("已有其他人更新目录，请刷新重试");
        }
        return new Snapshot(revision, start, demo, catalog);
    }

    void draft(SupplyActor user, long revision, Report report) {
        db.update("""
                INSERT INTO sc_substitution(dept_id,ticket,owner_id,applicant,state,revision,report_json,created_at)
                VALUES(?,?,?,?,'DRAFT',?,?,?)
                """, user.deptId(), report.ticket(), user.id(), user.name(), revision, pack(report), now());
    }

    int expireDrafts() {
        return db.update("DELETE FROM sc_substitution WHERE state='DRAFT' AND created_at < ?",
                Timestamp.valueOf(LocalDateTime.now().minusMinutes(30)));
    }

    private final RowMapper<Request> row = (rs, i) -> {
        Timestamp submitted = rs.getTimestamp("submitted_at");
        return new Request(rs.getLong("id"), rs.getLong("revision"), rs.getString("state"),
                rs.getLong("owner_id"), rs.getString("applicant"), rs.getObject("purchase_id", Long.class),
                rs.getTimestamp("created_at").toLocalDateTime(), submitted == null ? null : submitted.toLocalDateTime(),
                unpack(rs.getString("report_json"), Report.class));
    };

    Request ownedDraft(SupplyActor user, long start, String ticket) {
        return db.query("""
                SELECT * FROM sc_substitution WHERE dept_id=? AND owner_id=? AND ticket=? AND revision>=?
                AND state='DRAFT' FOR UPDATE
                """, row, user.deptId(), user.id(), ticket, start).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("分析已提交或失效，请重新分析"));
    }

    Request active(long dept, long start, long id) {
        return db.query("""
                SELECT * FROM sc_substitution WHERE dept_id=? AND id=? AND revision>=? AND state<>'DRAFT' FOR UPDATE
                """, row, dept, id, start).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("申请不存在或已归档"));
    }

    void transition(SupplyActor user, Request req, String next, String action, String note) {
        var time = now();
        if (db.update("""
                UPDATE sc_substitution SET state=?,submitted_at=COALESCE(submitted_at,?),purchase_id=?
                WHERE id=? AND dept_id=? AND state=?
                """, next, time, "RD".equals(next) ? Long.valueOf(user.id()) : req.purchaseId(),
                req.id(), user.deptId(), req.status()) != 1)
            throw new IllegalArgumentException("审批状态已改变，请刷新");
        db.update("""
                INSERT INTO sc_approval_record(dept_id,change_id,action_name,actor_id,actor_name,review_note,created_at)
                VALUES(?,?,?,?,?,?,?)
                """, user.deptId(), req.id(), action, user.id(), user.name(), note, time);
    }

    Change one(long dept, long start, long id) {
        return views(dept, List.of(active(dept, start, id))).get(0);
    }

    List<Change> list(SupplyActor user) {
        boolean review = user.permissions().stream().anyMatch(Set.of("PURCHASE", "RD", "PUBLISH")::contains);
        String filter = review ? "" : " AND s.owner_id=?";
        Object[] args = review ? new Object[]{user.deptId()} : new Object[]{user.deptId(), user.id()};
        List<Request> rows = db.query("""
                SELECT s.* FROM sc_substitution s JOIN sc_workspace w ON s.dept_id=w.dept_id
                WHERE s.dept_id=? AND s.revision>=w.start_revision AND s.state<>'DRAFT'
                """ + filter + " ORDER BY s.submitted_at DESC,s.id DESC LIMIT 100", row, args);
        return views(user.deptId(), rows);
    }

    private List<Change> views(long dept, List<Request> requests) {
        if (requests.isEmpty()) return List.of();
        var history = new HashMap<Long, List<Audit>>();
        List<Long> ids = new ArrayList<>();
        ids.add(dept);
        requests.forEach(r -> ids.add(r.id()));
        String marks = String.join(",", Collections.nCopies(requests.size(), "?"));
        db.query("SELECT * FROM sc_approval_record WHERE dept_id=? AND change_id IN (" + marks + ") ORDER BY id",
                rs -> {
                    var item = new Audit(rs.getString("action_name"), rs.getString("actor_name"),
                            rs.getString("review_note"), TIME.format(rs.getTimestamp("created_at").toLocalDateTime()));
                    history.computeIfAbsent(rs.getLong("change_id"), k -> new ArrayList<>()).add(item);
                }, ids.toArray());
        return requests.stream().map(r -> new Change(r.id(), r.status(), r.applicant(), TIME.format(r.submitted()),
                new Report(r.report().analysis(), r.report().evidence(), null, r.report().safety()),
                history.getOrDefault(r.id(), List.of()))).toList();
    }

    private Timestamp now() {
        return Timestamp.valueOf(LocalDateTime.now());
    }
}
