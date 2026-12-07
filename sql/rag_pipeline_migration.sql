-- 先备份；在部署新代码前执行一次。新增列不会删除已有文档。
CREATE TABLE IF NOT EXISTS rag_ingest_task (
    id VARCHAR(36) NOT NULL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    owner_id BIGINT NOT NULL,
    index_name VARCHAR(255) NOT NULL,
    state VARCHAR(20) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    execution_token VARCHAR(36),
    lease_until DATETIME,
    next_attempt_at DATETIME NOT NULL,
    error_code VARCHAR(100),
    create_time DATETIME NOT NULL,
    update_time DATETIME NOT NULL,
    INDEX idx_rag_task_dispatch(state,next_attempt_at),
    INDEX idx_rag_task_lease(state,lease_until),
    INDEX idx_rag_task_owner(owner_id,create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS rag_document (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    content LONGTEXT NOT NULL,
    category VARCHAR(100),
    embedding LONGTEXT,
    user_id BIGINT NOT NULL,
    status INT NOT NULL DEFAULT 0,
    create_time DATETIME,
    update_time DATETIME
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 用 INFORMATION_SCHEMA 保证重跑不会重复添加字段。
SET @rag_column_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'rag_document' AND column_name = 'index_version');
SET @rag_ddl = IF(@rag_column_exists = 0,
    'ALTER TABLE rag_document ADD COLUMN index_version VARCHAR(36) NULL COMMENT ''已发布索引批次''', 'SELECT 1');
PREPARE rag_stmt FROM @rag_ddl;
EXECUTE rag_stmt;
DEALLOCATE PREPARE rag_stmt;

SET @rag_column_exists = (SELECT COUNT(*) FROM information_schema.columns
    WHERE table_schema = DATABASE() AND table_name = 'rag_document' AND column_name = 'parsed_sections');
SET @rag_ddl = IF(@rag_column_exists = 0,
    'ALTER TABLE rag_document ADD COLUMN parsed_sections LONGTEXT NULL COMMENT ''解析后的结构化段落''', 'SELECT 1');
PREPARE rag_stmt FROM @rag_ddl;
EXECUTE rag_stmt;
DEALLOCATE PREPARE rag_stmt;

SET @rag_index_exists = (SELECT COUNT(*) FROM information_schema.statistics
    WHERE table_schema = DATABASE() AND table_name = 'rag_document' AND index_name = 'idx_rag_owner_status');
SET @rag_ddl = IF(@rag_index_exists = 0,
    'CREATE INDEX idx_rag_owner_status ON rag_document(user_id,status)', 'SELECT 1');
PREPARE rag_stmt FROM @rag_ddl;
EXECUTE rag_stmt;
DEALLOCATE PREPARE rag_stmt;
