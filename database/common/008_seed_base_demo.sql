-- 008_seed_base_demo.sql
-- 维护方：第一组（公共基础服务）
-- 内容：虚构演示数据，供三组联调登录、科室、医生、排班使用。禁止写入真实患者信息。
-- 说明：
--   1. 所有账号口令统一为演示口令 demo-only，库中只保存 BCrypt 摘要。
--   2. 排班日期用相对日期，脚本在任何一天执行都落在未来，避免联调时“日期已过”。
--   3. 排班 401 的 remaining_quota(6) 小于 quota(10)，用于展示“已被占用”的余号形态；
--      401 / 402 / 403 分别覆盖有号、满号、最后一号三种联调场景。
--   4. 本脚本可重复执行：全部使用 INSERT ... ON DUPLICATE KEY UPDATE（MySQL 8.0.19+ 别名写法），
--      固定编号不变，因此其它组引用 101/201/401 等编号的外键不会断；
--      重跑会把排班日期刷成相对今天的新日期，并复位演示用的剩余号源。
--   5. 只覆盖演示编号段（账号 1201-1203 / 1301-1303，患者 101-103，医生 201-203，
--      科室 301-302，排班 401-404，角色 1-2），不触碰其它组写入的数据。
SET NAMES utf8mb4;

INSERT INTO sys_role (id, code) VALUES
    (1, 'PATIENT'),
    (2, 'DOCTOR') AS new
ON DUPLICATE KEY UPDATE code = new.code;

-- 口令 demo-only 的 BCrypt 摘要（strength 10），六个账号共用
INSERT INTO sys_user (id, username, password_hash, enabled) VALUES
    (1201, 'demo_patient',   '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1202, 'sample_patient', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1203, 'other_patient',  '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1301, 'demo_doctor',    '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1302, 'sample_doctor',  '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1303, 'cardio_doctor',  '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1) AS new
ON DUPLICATE KEY UPDATE
    username = new.username,
    password_hash = new.password_hash,
    enabled = new.enabled;

INSERT INTO sys_user_role (user_id, role_id) VALUES
    (1201, 1), (1202, 1), (1203, 1),
    (1301, 2), (1302, 2), (1303, 2) AS new
ON DUPLICATE KEY UPDATE role_id = new.role_id;

INSERT INTO base_department (id, code, name, description) VALUES
    (301, 'GP',   '全科门诊',   '综合门诊，常见病与慢病随访'),
    (302, 'CARD', '心血管内科', '高血压、冠心病等心血管疾病门诊') AS new
ON DUPLICATE KEY UPDATE
    code = new.code,
    name = new.name,
    description = new.description;

INSERT INTO base_patient (id, user_id, medical_record_no, name, gender, birth_date) VALUES
    (101, 1201, 'MR0001', '演示患者',     'MALE',   '1998-03-12'),
    (102, 1202, 'MR0002', '样例患者',     'FEMALE', '1985-07-21'),
    (103, 1203, 'MR0003', '越权测试患者', 'FEMALE', '1990-11-02') AS new
ON DUPLICATE KEY UPDATE
    user_id = new.user_id,
    medical_record_no = new.medical_record_no,
    name = new.name,
    gender = new.gender,
    birth_date = new.birth_date;

INSERT INTO base_doctor (id, user_id, department_id, name, title, specialty) VALUES
    (201, 1301, 301, '演示医生',   '主治医师',   '全科常见病与慢病管理'),
    (202, 1302, 301, '样例医生',   '副主任医师', '呼吸道感染与发热待查'),
    (203, 1303, 302, '心内科医生', '主治医师',   '高血压与冠心病随访') AS new
ON DUPLICATE KEY UPDATE
    user_id = new.user_id,
    department_id = new.department_id,
    name = new.name,
    title = new.title,
    specialty = new.specialty;

-- 重跑时日期与剩余号源一起复位：402 满号、403 只剩 1 个，是三组联调需要的固定形态
INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota) VALUES
    (401, 201, 301, CURDATE() + INTERVAL 1 DAY, 'MORNING',   10, 6),
    (402, 201, 301, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON',  5, 0),
    (403, 202, 301, CURDATE() + INTERVAL 2 DAY, 'MORNING',    3, 1),
    (404, 203, 302, CURDATE() + INTERVAL 2 DAY, 'MORNING',    8, 8) AS new
ON DUPLICATE KEY UPDATE
    doctor_id = new.doctor_id,
    department_id = new.department_id,
    visit_date = new.visit_date,
    time_slot = new.time_slot,
    quota = new.quota,
    remaining_quota = new.remaining_quota;
