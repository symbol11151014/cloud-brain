-- 005_create_base_patient.sql
-- 维护方：第一组（公共基础服务）　对应契约：GET /patients/{id}
-- 患者档案与登录账号一一对应，user_id 与病历号分别唯一。
SET NAMES utf8mb4;

CREATE TABLE base_patient (
    id                BIGINT      NOT NULL AUTO_INCREMENT COMMENT '患者编号，对应 API 的 patientId',
    user_id           BIGINT      NOT NULL COMMENT '账号编号，sys_user.id',
    medical_record_no VARCHAR(64) NOT NULL COMMENT '病历号，唯一',
    name              VARCHAR(64) NOT NULL COMMENT '姓名',
    gender            VARCHAR(32) NOT NULL COMMENT '性别，取值 MALE / FEMALE / UNKNOWN',
    birth_date        DATE        NOT NULL COMMENT '出生日期',
    created_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at        DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_base_patient_user (user_id),
    UNIQUE KEY uk_base_patient_mr_no (medical_record_no),
    CONSTRAINT fk_base_patient_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '患者档案';
