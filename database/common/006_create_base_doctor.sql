-- 006_create_base_doctor.sql
-- 维护方：第一组（公共基础服务）　对应契约：GET /doctors、GET /doctors/{id}
SET NAMES utf8mb4;

CREATE TABLE base_doctor (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '医生编号，对应 API 的 doctorId',
    user_id       BIGINT       NOT NULL COMMENT '账号编号，sys_user.id',
    department_id BIGINT       NOT NULL COMMENT '所属科室，base_department.id',
    name          VARCHAR(64)  NOT NULL COMMENT '姓名',
    title         VARCHAR(64)  NOT NULL COMMENT '职称',
    specialty     VARCHAR(255) NOT NULL COMMENT '擅长方向',
    created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_base_doctor_user (user_id),
    KEY idx_base_doctor_department (department_id),
    CONSTRAINT fk_base_doctor_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_base_doctor_department FOREIGN KEY (department_id) REFERENCES base_department (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '医生';
