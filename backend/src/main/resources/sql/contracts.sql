CREATE TABLE IF NOT EXISTS crm_contract (
 id VARCHAR(36) PRIMARY KEY,
 project_id BIGINT NOT NULL,
 original_name VARCHAR(180) NOT NULL,
 file_size BIGINT NOT NULL,
 note VARCHAR(500) NOT NULL DEFAULT '',
 created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 INDEX idx_contract_project (project_id,created_at),
 CONSTRAINT fk_contract_project FOREIGN KEY (project_id) REFERENCES project(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
