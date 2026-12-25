-- 002_create_sys_role.sql
-- 维护方：第一组（公共基础服务）　对应契约：Role 枚举 PATIENT / DOCTOR
-- 契约只有患者与医生两种角色，新增角色必须先改 OpenAPI 再改本表。
SET NAMES utf8mb4;

CREATE TABLE sys_role (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '角色编号',
    code       VARCHAR(32) NOT NULL COMMENT '角色码，取值 PATIENT / DOCTOR',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '角色字典';
