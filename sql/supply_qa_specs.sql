-- 膳链智审 · 本机 MySQL 8 旧演示库增量补齐。只生成文本，混合检索需另建索引。
SET NAMES utf8mb4;
USE supply_qa;
START TRANSACTION;
SELECT revision FROM sc_workspace WHERE dept_id = 103 AND is_demo = 1 FOR UPDATE;

-- 仅补齐演示目录中的原料规格书。保留旧文档、审批记录和个人绑定。
INSERT INTO rag_document (title, content, category, user_id, status, create_time, update_time, index_version)
SELECT CONCAT(m.code, ' · ', m.brand, ' ', m.material_name, ' · ', m.spec_version, ' · ', m.supplier, ' · 示例规格书'),
       CONCAT(m.code, ' ', m.brand, ' ', m.material_name, '，规格版本 ', m.spec_version, '。', CHAR(10),
              '供应商：', m.supplier, '。原料类别：', m.kind, '。每包净含量：', m.pack_size, ' ', m.base_unit, '。', CHAR(10),
              '配料：', COALESCE(NULLIF(m.ingredients, ''), '未提供，待核实'), '。', CHAR(10),
              '过敏原（目录记录）：', COALESCE(NULLIF(m.allergens, ''), '未提供，待核实'), '。', CHAR(10),
              '钠含量：', COALESCE(CONCAT(m.sodium, ' mg/100g'), '未提供，待核实'), '。', CHAR(10),
              '仅供膳链智审演示，数据来自示例原料目录。实际采购请核对供应商原件及批次检测报告。'),
       '演示原料规格书', u.user_id, 1, NOW(), NOW(), UUID()
FROM sc_workspace w
JOIN sc_catalog_version v ON v.dept_id = w.dept_id AND v.revision = w.revision
JOIN sys_user u ON u.dept_id = w.dept_id AND u.user_name = 'qa_ops' AND u.del_flag = '0'
CROSS JOIN JSON_TABLE(v.catalog_json, '$.materials[*]' COLUMNS (
    code VARCHAR(40) PATH '$.code',
    brand VARCHAR(100) PATH '$.brand',
    material_name VARCHAR(100) PATH '$.name',
    spec_version VARCHAR(100) PATH '$.specVersion',
    supplier VARCHAR(100) PATH '$.supplier',
    kind VARCHAR(100) PATH '$.category',
    pack_size VARCHAR(40) PATH '$.packSize',
    base_unit VARCHAR(8) PATH '$.unit',
    ingredients TEXT PATH '$.ingredients',
    allergens TEXT PATH '$.allergens',
    sodium VARCHAR(40) PATH '$.sodium'
)) AS m
LEFT JOIN rag_document d ON d.user_id = u.user_id AND d.status = 1 AND NULLIF(d.index_version, '') IS NOT NULL
    AND REGEXP_LIKE(d.content, CONCAT('(^|[^A-Za-z0-9_.-])', m.code, '([^A-Za-z0-9_.-]|$)') COLLATE utf8mb4_unicode_ci, 'c')
    AND REGEXP_LIKE(d.content, '(^|[^A-Za-z0-9_.-])V1[.]0([^A-Za-z0-9_.-]|$)', 'c')
WHERE DATABASE() = 'supply_qa' AND w.dept_id = 103 AND w.is_demo = 1
    AND m.code REGEXP '^MAT-0(0[1-9]|[1-4][0-9]|50)$' AND m.spec_version = 'V1.0'
    AND d.id IS NULL
ORDER BY m.code;

SELECT ROW_COUNT() AS added_specifications;
COMMIT;
