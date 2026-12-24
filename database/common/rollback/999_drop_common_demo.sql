-- rollback/999_drop_common_demo.sql
-- 仅用于独立测试库或本机开发库的回退，禁止在生产库或含有共享数据的库上执行。
-- 该目录不参与 database/common 的顺序执行，必须手工指定。
-- 回退顺序与建表顺序相反，先解除引用再删表。
SET NAMES utf8mb4;

DROP TABLE IF EXISTS base_schedule;
DROP TABLE IF EXISTS base_doctor;
DROP TABLE IF EXISTS base_patient;
DROP TABLE IF EXISTS base_department;
DROP TABLE IF EXISTS sys_user_role;
DROP TABLE IF EXISTS sys_role;
DROP TABLE IF EXISTS sys_user;
