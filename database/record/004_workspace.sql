-- MySQL 8.4，完成 003 后执行。暂存序号在放弃、提交后仍保留，避免迟到请求覆盖。
CREATE TABLE emr_working_copy (
  encounter_id BIGINT NOT NULL, doctor_id BIGINT NOT NULL, patient_id BIGINT NOT NULL,
  revision INT NOT NULL DEFAULT 0, base_version INT NOT NULL DEFAULT 0, payload JSON,
  source_digest CHAR(64), updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY(encounter_id,doctor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_review (
  id CHAR(36) PRIMARY KEY, record_id BIGINT NOT NULL, version INT NOT NULL, doctor_id BIGINT NOT NULL,
  source_digest CHAR(64) NOT NULL, mode VARCHAR(12) NOT NULL, issues JSON NOT NULL,
  decisions JSON, reviewed_at DATETIME(3), created_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  INDEX ix_review(record_id,version,doctor_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_reference (
  record_id BIGINT NOT NULL, version INT NOT NULL, target_field VARCHAR(48) NOT NULL,
  source_record_id BIGINT NOT NULL, source_version INT NOT NULL, actor_id BIGINT NOT NULL,
  modified BOOLEAN NOT NULL,
  PRIMARY KEY(record_id,version,target_field)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 只保存动作、字段名、关联标识与结果，正文从有权限的病历版本读取。
CREATE TABLE emr_audit_event (
  id BIGINT PRIMARY KEY AUTO_INCREMENT, actor_id BIGINT NOT NULL, encounter_id BIGINT NOT NULL,
  record_id BIGINT, version INT, action VARCHAR(48) NOT NULL, result VARCHAR(12) NOT NULL,
  code INT NOT NULL, trace_id CHAR(36) NOT NULL, field_names VARCHAR(255) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  INDEX ix_event(encounter_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 幂等回执只用于模块内写入。键已按登录人隔离。
CREATE TABLE emr_workspace_receipt (
  token CHAR(64) PRIMARY KEY, fingerprint CHAR(64) NOT NULL, response JSON NOT NULL,
  created_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
