-- 003_create_sys_user_role.sql
-- 维护方：第一组（公共基础服务）　登录时据此判定“当前角色”
SET NAMES utf8mb4;

CREATE TABLE sys_user_role (
    id         BIGINT      NOT NULL AUTO_INCREMENT COMMENT '关系编号',
    user_id    BIGINT      NOT NULL COMMENT '账号编号，sys_user.id',
    role_id    BIGINT      NOT NULL COMMENT '角色编号，sys_role.id',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_role (user_id, role_id),
    KEY idx_sys_user_role_role (role_id),
    CONSTRAINT fk_sys_user_role_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_sys_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '账号与角色关系';
