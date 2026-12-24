CREATE TABLE triage_message (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    session_id BIGINT NOT NULL,
    sender VARCHAR(32) NOT NULL,
    content TEXT NOT NULL,
    INDEX idx_session_time (session_id, created_at, id),
    FOREIGN KEY (session_id) REFERENCES triage_session(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
