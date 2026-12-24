-- 008_seed_base_demo.sql
-- 维护方：第一组（公共基础服务）
-- 内容：虚构演示数据，供三组联调登录、科室、医生、排班使用。禁止写入真实患者信息。
-- 说明：
--   1. 所有账号口令统一为演示口令 demo-only，库中只保存 BCrypt 摘要。
--   2. 排班日期用相对日期，脚本在任何一天执行都落在未来，避免联调时“日期已过”。
--   3. 排班 401 的 remaining_quota(6) 小于 quota(10)，用于展示“已被占用”的余号形态；
--      401 / 402 / 403 分别覆盖有号、满号、最后一号三种联调场景。
--   4. 仅对新库执行一次；重复执行会因主键冲突失败，重跑请先执行 rollback 目录脚本。
SET NAMES utf8mb4;

INSERT INTO sys_role (id, code) VALUES
    (1, 'PATIENT'),
    (2, 'DOCTOR');

-- 口令 demo-only 的 BCrypt 摘要（strength 10），六个账号共用
INSERT INTO sys_user (id, username, password_hash, enabled) VALUES
    (1201, 'demo_patient',   '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1202, 'sample_patient', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1203, 'other_patient',  '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1301, 'demo_doctor',    '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1302, 'sample_doctor',  '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1303, 'cardio_doctor',  '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1);

INSERT INTO sys_user_role (user_id, role_id) VALUES
    (1201, 1), (1202, 1), (1203, 1),
    (1301, 2), (1302, 2), (1303, 2);

INSERT INTO base_department (id, code, name, description) VALUES
    (301, 'GP',   '全科门诊',   '综合门诊，常见病与慢病随访'),
    (302, 'CARD', '心血管内科', '高血压、冠心病等心血管疾病门诊');

INSERT INTO base_patient (id, user_id, medical_record_no, name, gender, birth_date) VALUES
    (101, 1201, 'MR0001', '演示患者',     'MALE',   '1998-03-12'),
    (102, 1202, 'MR0002', '样例患者',     'FEMALE', '1985-07-21'),
    (103, 1203, 'MR0003', '越权测试患者', 'FEMALE', '1990-11-02');

INSERT INTO base_doctor (id, user_id, department_id, name, title, specialty) VALUES
    (201, 1301, 301, '演示医生',   '主治医师',   '全科常见病与慢病管理'),
    (202, 1302, 301, '样例医生',   '副主任医师', '呼吸道感染与发热待查'),
    (203, 1303, 302, '心内科医生', '主治医师',   '高血压与冠心病随访');

INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota) VALUES
    (401, 201, 301, CURDATE() + INTERVAL 1 DAY, 'MORNING',   10, 6),
    (402, 201, 301, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON',  5, 0),
    (403, 202, 301, CURDATE() + INTERVAL 2 DAY, 'MORNING',    3, 1),
    (404, 203, 302, CURDATE() + INTERVAL 2 DAY, 'MORNING',    8, 8);
