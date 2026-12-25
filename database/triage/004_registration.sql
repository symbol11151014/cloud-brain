-- 首版挂号与就诊表。依赖 database/triage/001-003 和 database/common 中的基础表。
-- session_id 为空表示直接挂号；有值时由应用校验会话归属。
CREATE TABLE triage_registration (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NULL,
    patient_id BIGINT NOT NULL,
    schedule_id BIGINT NOT NULL,
    -- 候诊列表快照；WAITING 阶段不能通过患者档案 API 读取。
    patient_name VARCHAR(64) NOT NULL,
    medical_record_no VARCHAR(64) NOT NULL,
    queue_number INT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'BOOKED',
    checked_in_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_triage_registration_session UNIQUE (session_id),
    CONSTRAINT uk_triage_registration_patient_schedule UNIQUE (patient_id, schedule_id),
    CONSTRAINT uk_triage_registration_schedule_queue UNIQUE (schedule_id, queue_number),
    CONSTRAINT ck_triage_registration_status CHECK (status IN ('BOOKED', 'CHECKED_IN')),
    INDEX idx_triage_registration_patient_time (patient_id, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 挂号成功时同步创建 WAITING 就诊，使医生候诊队列立即具备本次医患关联。
CREATE TABLE base_encounter (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    registration_id BIGINT NOT NULL,
    patient_id BIGINT NOT NULL,
    doctor_id BIGINT NOT NULL,
    department_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'WAITING',
    started_at DATETIME(3) NULL,
    completed_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_base_encounter_registration UNIQUE (registration_id),
    CONSTRAINT fk_base_encounter_registration FOREIGN KEY (registration_id)
        REFERENCES triage_registration (id),
    CONSTRAINT ck_base_encounter_status CHECK (status IN ('WAITING', 'IN_PROGRESS', 'COMPLETED')),
    INDEX idx_base_encounter_doctor_status_time (doctor_id, status, created_at, id),
    INDEX idx_base_encounter_patient_time (patient_id, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 挂号请求专用幂等记录。申请、挂号、就诊和资源编号在同一事务中提交。
CREATE TABLE triage_registration_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    patient_id BIGINT NOT NULL,
    request_key VARCHAR(128) NOT NULL,
    request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    registration_id BIGINT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_triage_registration_request UNIQUE (patient_id, request_key),
    CONSTRAINT uk_triage_registration_request_registration UNIQUE (registration_id),
    CONSTRAINT fk_triage_registration_request_registration FOREIGN KEY (registration_id)
        REFERENCES triage_registration (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 接诊和完成各自只允许一次状态迁移，并保存客户端重试键。
CREATE TABLE triage_encounter_request (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    encounter_id BIGINT NOT NULL,
    operation_id VARCHAR(32) NOT NULL,
    request_key VARCHAR(128) NOT NULL,
    request_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT uk_triage_encounter_operation UNIQUE (encounter_id, operation_id),
    CONSTRAINT fk_triage_encounter_request_encounter FOREIGN KEY (encounter_id)
        REFERENCES base_encounter (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
