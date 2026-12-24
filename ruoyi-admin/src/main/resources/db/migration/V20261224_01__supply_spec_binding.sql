-- 个人规格书关联。演示轮次、部门和上传人均隔离，重新索引后需重新确认。
CREATE TABLE IF NOT EXISTS sc_spec_binding (
    dept_id BIGINT NOT NULL,
    start_revision BIGINT NOT NULL,
    owner_id BIGINT NOT NULL,
    material_code VARCHAR(40) NOT NULL,
    supplier VARCHAR(100) NOT NULL,
    spec_version VARCHAR(100) NOT NULL,
    document_id BIGINT NOT NULL,
    index_version VARCHAR(128) NOT NULL,
    bound_at DATETIME NOT NULL,
    PRIMARY KEY (dept_id, start_revision, owner_id, material_code),
    UNIQUE KEY uk_sc_spec_document (dept_id, start_revision, owner_id, document_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
