-- MySQL 8.4 LTS. Use an empty module schema in cloud_hospital.
CREATE TABLE emr_health_profile (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  patient_id BIGINT NOT NULL UNIQUE,
  past_history TEXT,
  allergies JSON,
  current_medications JSON,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_workflow (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  encounter_id BIGINT NOT NULL,
  intent TEXT,
  rule_code VARCHAR(64),
  status VARCHAR(32) NOT NULL,
  failure_reason TEXT,
  execute_key CHAR(64) UNIQUE,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  INDEX ix_workflow_encounter(encounter_id),
  CHECK (status IN ('READY','RUNNING','SUCCEEDED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_step (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  workflow_id BIGINT NOT NULL,
  step_no INT NOT NULL,
  action VARCHAR(64) NOT NULL,
  status VARCHAR(32) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE(workflow_id,step_no),
  FOREIGN KEY (workflow_id) REFERENCES emr_workflow(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_note (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  workflow_id BIGINT NOT NULL,
  encounter_id BIGINT NOT NULL,
  content TEXT NOT NULL,
  prescription_ids JSON NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  INDEX ix_note_encounter(encounter_id,created_at),
  FOREIGN KEY (workflow_id) REFERENCES emr_workflow(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  encounter_id BIGINT NOT NULL UNIQUE,
  patient_id BIGINT NOT NULL,
  doctor_id BIGINT NOT NULL,
  note_id BIGINT NOT NULL,
  clinical_info JSON NOT NULL,
  diagnoses JSON NOT NULL,
  prescriptions JSON NOT NULL,
  assessment TEXT NOT NULL,
  status VARCHAR(32) NOT NULL,
  version INT NOT NULL DEFAULT 1,
  draft_key CHAR(64) NOT NULL UNIQUE,
  draft_hash CHAR(64) NOT NULL,
  draft_response JSON,
  archived_at DATETIME(3),
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  INDEX ix_record_patient(patient_id,status,created_at),
  FOREIGN KEY (note_id) REFERENCES emr_note(id),
  CHECK (version > 0),
  CHECK ((status='DRAFT' AND archived_at IS NULL) OR (status='ARCHIVED' AND archived_at IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE emr_archive (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  record_id BIGINT NOT NULL UNIQUE,
  version INT NOT NULL,
  snapshot JSON NOT NULL,
  operator_id BIGINT NOT NULL,
  archive_key CHAR(64) NOT NULL UNIQUE,
  archive_hash CHAR(64) NOT NULL,
  archived_at DATETIME(3) NOT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  FOREIGN KEY (record_id) REFERENCES emr_record(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
