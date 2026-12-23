-- 按后台部门隔离。目录版本和申请快照不可变，只有当前版本指针和审批状态会更新。
CREATE TABLE IF NOT EXISTS sc_workspace (
    dept_id BIGINT NOT NULL PRIMARY KEY,
    revision BIGINT NOT NULL,
    start_revision BIGINT NOT NULL,
    is_demo TINYINT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sc_catalog_version (
    dept_id BIGINT NOT NULL,
    revision BIGINT NOT NULL,
    catalog_json LONGTEXT NOT NULL,
    operator_id BIGINT NOT NULL,
    change_id BIGINT NULL,
    created_at DATETIME NOT NULL,
    PRIMARY KEY (dept_id, revision)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sc_substitution (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dept_id BIGINT NOT NULL,
    ticket VARCHAR(36) NOT NULL UNIQUE,
    owner_id BIGINT NOT NULL,
    applicant VARCHAR(100) NOT NULL,
    state VARCHAR(20) NOT NULL,
    revision BIGINT NOT NULL,
    report_json LONGTEXT NOT NULL,
    created_at DATETIME NOT NULL,
    submitted_at DATETIME NULL,
    purchase_id BIGINT NULL,
    INDEX idx_sc_pending (dept_id, state, id),
    INDEX idx_sc_expiry (state, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS sc_approval_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    dept_id BIGINT NOT NULL,
    change_id BIGINT NOT NULL,
    action_name VARCHAR(20) NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(100) NOT NULL,
    review_note VARCHAR(1000) NOT NULL,
    created_at DATETIME NOT NULL,
    INDEX idx_sc_history (dept_id, change_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
