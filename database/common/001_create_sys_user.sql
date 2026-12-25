-- 001_create_sys_user.sql
-- 维护方：第一组（公共基础服务）　对应契约：POST /auth/login、GET /auth/me
-- 执行前提：已创建数据库 cloud_hospital（InnoDB / utf8mb4 / utf8mb4_0900_ai_ci）
SET NAMES utf8mb4;

CREATE TABLE sys_user (
    id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '账号编号，对应 API 的 userId',
    username      VARCHAR(64)  NOT NULL COMMENT '登录名，全局唯一',
    password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 摘要，禁止明文',
    enabled       TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '1 启用，0 停用',
    created_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间（上海时间）',
    updated_at    DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间（上海时间）',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '登录账号';
