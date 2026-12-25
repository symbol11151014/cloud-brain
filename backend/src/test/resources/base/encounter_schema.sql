CREATE TABLE IF NOT EXISTS base_encounter (
    id            BIGINT       NOT NULL PRIMARY KEY,
    patient_id    BIGINT       NOT NULL,
    doctor_id     BIGINT       NOT NULL,
    department_id BIGINT,
    status        VARCHAR(16)  NOT NULL
);
