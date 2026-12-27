CREATE TABLE sc_eval_dataset (
  id CHAR(36) PRIMARY KEY,
  dept_id BIGINT NOT NULL,
  owner_id BIGINT NOT NULL,
  title VARCHAR(80) NOT NULL,
  kind VARCHAR(16) NOT NULL,
  version_no INT NOT NULL,
  locked TINYINT NOT NULL,
  revision BIGINT NOT NULL,
  updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  INDEX ix_eval_owner (dept_id, owner_id, updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sc_eval_case (
  dataset_id CHAR(36) NOT NULL,
  ordinal_no INT NOT NULL,
  case_json LONGTEXT NOT NULL,
  PRIMARY KEY (dataset_id, ordinal_no),
  FOREIGN KEY (dataset_id) REFERENCES sc_eval_dataset(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sc_eval_task (
  id CHAR(36) PRIMARY KEY,
  dept_id BIGINT NOT NULL,
  owner_id BIGINT NOT NULL,
  snapshot_json LONGTEXT NOT NULL,
  summary_json TEXT NOT NULL,
  total INT NOT NULL,
  completed INT NOT NULL DEFAULT 0,
  state VARCHAR(16) NOT NULL,
  lease_id CHAR(36),
  lease_until BIGINT,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  INDEX ix_eval_history (dept_id, owner_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE sc_eval_result (
  task_id CHAR(36) NOT NULL,
  ordinal_no INT NOT NULL,
  result_json LONGTEXT NOT NULL,
  PRIMARY KEY (task_id, ordinal_no),
  FOREIGN KEY (task_id) REFERENCES sc_eval_task(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
