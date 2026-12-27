package com.ruoyi.supply;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.*;
import java.util.regex.Pattern;

import static com.ruoyi.supply.SupplyTypes.*;

@Service
public class SupplyBindings {
    private final JdbcTemplate db;
    private final SupplyStore store;
    private final SupplyEvidence evidence;

    public SupplyBindings(DataSource source, SupplyStore store, SupplyEvidence evidence) {
        db = new JdbcTemplate(source);
        this.store = store;
        this.evidence = evidence;
    }

    public record Selection(long revision, String code, Long documentId, String indexVersion) {}
    public record Binding(String code, String supplier, String specVersion, long documentId, String indexVersion) {}

    public List<Binding> list(SupplyActor user) {
        return db.query("""
                SELECT b.*, d.index_version AS published_version FROM sc_spec_binding b
                JOIN sc_workspace w ON w.dept_id=b.dept_id AND w.start_revision=b.start_revision
                JOIN rag_document d ON d.id=b.document_id AND d.user_id=b.owner_id AND d.status=1
                WHERE b.dept_id=? AND b.owner_id=?
                """, (rs, n) -> !rs.getString("index_version").equals(rs.getString("published_version")) ? null
                : new Binding(rs.getString("material_code"), rs.getString("supplier"),
                rs.getString("spec_version"), rs.getLong("document_id"), rs.getString("index_version")),
                user.deptId(), user.id()).stream().filter(Objects::nonNull).toList();
    }

    @Transactional
    public void bind(SupplyActor user, Selection input, boolean remove) {
        var snapshot = store.load(user.deptId(), true);
        if (input.revision() != snapshot.revision()) throw new IllegalArgumentException("目录已更新，请刷新");
        Material m = SupplyTools.material(snapshot.catalog(), input.code());
        if (remove) {
            var prior = current(user.deptId(), user.id(), snapshot.start(), m);
            if (input.documentId() == null || prior.documentId() != input.documentId()
                    || !prior.indexVersion().equals(input.indexVersion()))
                throw new IllegalArgumentException("规格书绑定已更新，请刷新");
        } else {
            var doc = evidence.selected(input.documentId(), user.id());
            if (doc == null || !doc.getIndexVersion().equals(input.indexVersion()))
                throw new IllegalArgumentException("规格书版本已变化，请刷新资料后确认");
            String body = Objects.toString(doc.getContent(), "");
            if (!contains(body, m.code()) || !contains(body, m.specVersion()))
                throw new IllegalArgumentException("规格书正文必须包含独立的原料编码 " + m.code() + " 和规格版本 " + m.specVersion());
        }
        db.update("DELETE FROM sc_spec_binding WHERE dept_id=? AND start_revision=? AND owner_id=? AND material_code=?",
                user.deptId(), snapshot.start(), user.id(), m.code());
        if (remove) return;
        try {
            db.update("""
                    INSERT INTO sc_spec_binding(dept_id,start_revision,owner_id,material_code,supplier,spec_version,
                        document_id,index_version,bound_at) VALUES(?,?,?,?,?,?,?,?,CURRENT_TIMESTAMP)
                    """, user.deptId(), snapshot.start(), user.id(), m.code(), m.supplier(), m.specVersion(),
                    input.documentId(), input.indexVersion());
        } catch (DuplicateKeyException conflict) {
            throw new IllegalArgumentException("该规格书已关联其他原料，请先解除原关联");
        }
    }

    private boolean contains(String body, String token) {
        return Pattern.compile("(?<![A-Za-z0-9_.-])" + Pattern.quote(token) + "(?![A-Za-z0-9_.-])").matcher(body).find();
    }

    private Binding current(long dept, long owner, long start, Material m) {
        return db.query("""
                SELECT supplier,spec_version,document_id,index_version FROM sc_spec_binding
                WHERE dept_id=? AND owner_id=? AND start_revision=? AND material_code=?
                """, (rs, n) -> new Binding(m.code(), rs.getString(1), rs.getString(2), rs.getLong(3), rs.getString(4)),
                dept, owner, start, m.code()).stream()
                .filter(b -> m.supplier().equals(b.supplier()) && m.specVersion().equals(b.specVersion()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException(m.code() + " 缺少当前版本的个人规格书，请在替代分析中绑定"));
    }

    public EvidenceResult lookup(SupplyActor user, SupplyStore.Snapshot snapshot, Material m) {
        return lookup(user, snapshot, m, List.of());
    }

    EvidenceResult lookup(SupplyActor user, SupplyStore.Snapshot snapshot, Material m, List<SpecField> fields) {
        var b = current(user.deptId(), user.id(), snapshot.start(), m);
        return evidence.lookup(m, user.id(), b.documentId(), b.indexVersion(), fields);
    }

    public void check(long dept, long owner, long start, Material material, Long id, String version) {
        if (id == null) return;
        var b = current(dept, owner, start, material);
        if (b.documentId() != id || version != null && !b.indexVersion().equals(version))
            throw new IllegalArgumentException(material.code() + " 的规格书关联已改变，请重新确认并分析");
        if (version == null && !b.indexVersion().equals(evidence.selected(id, owner).getIndexVersion()))
            throw new IllegalArgumentException("规格书已重新发布，请重新绑定");
    }

    public void verify(long dept, long owner, long start, Analysis analysis, List<Evidence> sources) {
        for (String side : List.of("SOURCE", "TARGET")) {
            var rows = sources.stream().filter(e -> side.equals(e.side())).toList();
            if (rows.isEmpty()) throw new IllegalArgumentException("缺少双方规格书证据，请补齐后重新分析");
            for (var row : rows) check(dept, owner, start, "SOURCE".equals(side) ? analysis.source() : analysis.target(),
                    row.documentId(), row.indexVersion());
        }
    }
}
