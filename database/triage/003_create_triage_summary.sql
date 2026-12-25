CREATE TABLE triage_summary (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    session_id BIGINT NOT NULL UNIQUE,
    chief_complaint TEXT NOT NULL,
    symptoms JSON NOT NULL,
    duration TEXT,
    recommended_department_id BIGINT,
    FOREIGN KEY (session_id) REFERENCES triage_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
