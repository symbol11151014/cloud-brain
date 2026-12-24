-- 004_create_base_department.sql
-- 维护方：第一组（公共基础服务）　对应契约：GET /departments
SET NAMES utf8mb4;

CREATE TABLE base_department (
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '科室编号，对应 API 的 departmentId',
    code        VARCHAR(64)  NOT NULL COMMENT '科室编码，唯一',
    name        VARCHAR(64)  NOT NULL COMMENT '科室名称',
    description VARCHAR(255) NOT NULL DEFAULT '' COMMENT '简介',
    created_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at  DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_base_department_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '科室';
