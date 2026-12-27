-- 只读检查。用 Navicat 在 localhost_3306 中选择“运行 SQL 文件”或逐条执行。
USE supply_qa;

SELECT @@port AS mysql_port, DATABASE() AS db_name, w.dept_id, w.is_demo, w.revision,
       JSON_LENGTH(v.catalog_json, '$.materials') AS materials,
       JSON_LENGTH(v.catalog_json, '$.recipes') AS recipes
FROM sc_workspace w
JOIN sc_catalog_version v ON v.dept_id = w.dept_id AND v.revision = w.revision;

-- 当前部门目录中的原料、规格、采购报价及库存。
SELECT w.dept_id, m.*
FROM sc_workspace w
JOIN sc_catalog_version v ON v.dept_id = w.dept_id AND v.revision = w.revision
CROSS JOIN JSON_TABLE(v.catalog_json, '$.materials[*]' COLUMNS (
    code VARCHAR(40) PATH '$.code',
    material_name VARCHAR(100) PATH '$.name',
    brand VARCHAR(100) PATH '$.brand',
    supplier VARCHAR(100) PATH '$.supplier',
    spec_version VARCHAR(100) PATH '$.specVersion',
    pack_size DECIMAL(16,6) PATH '$.packSize',
    base_unit VARCHAR(8) PATH '$.unit',
    price_per_pack DECIMAL(16,6) PATH '$.price',
    stock_packs INT PATH '$.stock'
)) AS m
ORDER BY w.dept_id, m.code;

-- 初始演示账号应有 50 个原料编码对应的规格书。此处仅检查 MySQL 文本，索引片段在资料入库页查看。
SELECT COUNT(*) AS spec_documents, COUNT(DISTINCT LEFT(d.content, 7)) AS material_codes
FROM rag_document d JOIN sys_user u ON u.user_id = d.user_id
WHERE u.user_name = 'qa_ops' AND u.dept_id = 103 AND d.status = 1
  AND NULLIF(d.index_version, '') IS NOT NULL AND d.content REGEXP '^MAT-[0-9]{3} '
  AND (d.category = '演示原料规格书' OR d.title IN ('示例 A 品牌调味酱规格书', '示例 B 品牌调味酱规格书'));

-- 每行是一项配方用料。PREP 是半成品，DISH 是菜品。
SELECT w.dept_id, r.*
FROM sc_workspace w
JOIN sc_catalog_version v ON v.dept_id = w.dept_id AND v.revision = w.revision
CROSS JOIN JSON_TABLE(v.catalog_json, '$.recipes[*]' COLUMNS (
    recipe_code VARCHAR(40) PATH '$.code',
    recipe_name VARCHAR(100) PATH '$.name',
    recipe_type VARCHAR(8) PATH '$.type',
    recipe_version INT PATH '$.version',
    NESTED PATH '$.items[*]' COLUMNS (
        ingredient_code VARCHAR(40) PATH '$.code',
        quantity DECIMAL(16,6) PATH '$.quantity',
        base_unit VARCHAR(8) PATH '$.unit'
    )
)) AS r
ORDER BY w.dept_id, r.recipe_code, r.ingredient_code;

-- 旧演示轮次的审批保留在数据库中，工作台只列出当前轮次。
SELECT s.id, s.dept_id, s.applicant, s.state, s.revision, s.submitted_at,
       IF(s.revision < w.start_revision, '已归档', '当前轮次') AS scope_name
FROM sc_substitution s JOIN sc_workspace w ON w.dept_id = s.dept_id
WHERE s.state <> 'DRAFT'
ORDER BY s.id DESC;
