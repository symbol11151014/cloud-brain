-- 009_seed_base_more_demo.sql
-- 维护方：第一组（公共基础服务）　轮次：第二轮（AI 核心 / Tool Calling 联调）
-- 内容：在 008 的基础上增量扩充演示数据，供 AI 科室匹配、医生推荐、排班与余号工具调用使用。
--       不改 008，也不改任何已合并脚本；本脚本只新增/更新演示编号段内的数据，可重复执行。
-- 规模：科室 10 → 15（新增 303-315），医生 20 → 30（新增 204-230），
--       排班 405 起新增，覆盖未来 1-7 天，另加“今天”的过期/有效对照班次。
-- 幂等与跨天重跑：
--   1. 全部 INSERT ... ON DUPLICATE KEY UPDATE（MySQL 8.0.19+ 行别名写法），编号固定，
--      重跑不会因主键冲突失败，也不会打断其它组引用 20x / 30x / 40x 编号的外键。
--   2. 排班用相对日期；跨天重跑前先把 405-599 段整体后移 30 天再写回，
--      避免 (doctor_id, visit_date, time_slot) 唯一键在日期平移时撞车。
--   3. 只碰演示编号段：账号 1304-1330、科室 303-315、医生 204-230、排班 405-499。
-- 号源形态（固定保留，供联调断言）：
--   满号 remaining=0、只剩一号 remaining=1、正常有号 remaining>=2；今天另有已过期与未过期各一条。
SET NAMES utf8mb4;

UPDATE base_schedule
   SET visit_date = visit_date - INTERVAL 30 DAY
 WHERE id BETWEEN 405 AND 599;

-- 口令与 008 一致：demo-only 的 BCrypt 摘要，全部演示账号共用
INSERT INTO sys_user (id, username, password_hash, enabled) VALUES
    (1304, 'cardio_doctor2 ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1305, 'resp_doctor1   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1306, 'resp_doctor2   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1307, 'gastro_doctor1 ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1308, 'gastro_doctor2 ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1309, 'neuro_doctor1  ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1310, 'neuro_doctor2  ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1311, 'endo_doctor1   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1312, 'endo_doctor2   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1313, 'surg_doctor1   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1314, 'surg_doctor2   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1315, 'ortho_doctor1  ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1316, 'ortho_doctor2  ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1317, 'ped_doctor1    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1318, 'ped_doctor2    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1319, 'derm_doctor1   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1320, 'derm_doctor2   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1321, 'ent_doctor1    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1322, 'ent_doctor2    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1323, 'oph_doctor1    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1324, 'oph_doctor2    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1325, 'dent_doctor1   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1326, 'dent_doctor2   ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1327, 'tcm_doctor1    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1328, 'tcm_doctor2    ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1329, 'rehab_doctor1  ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1330, 'rehab_doctor2  ', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1) AS new
ON DUPLICATE KEY UPDATE
    username = new.username,
    password_hash = new.password_hash,
    enabled = new.enabled;

INSERT INTO sys_user_role (user_id, role_id) VALUES
    (1304, 2),
    (1305, 2),
    (1306, 2),
    (1307, 2),
    (1308, 2),
    (1309, 2),
    (1310, 2),
    (1311, 2),
    (1312, 2),
    (1313, 2),
    (1314, 2),
    (1315, 2),
    (1316, 2),
    (1317, 2),
    (1318, 2),
    (1319, 2),
    (1320, 2),
    (1321, 2),
    (1322, 2),
    (1323, 2),
    (1324, 2),
    (1325, 2),
    (1326, 2),
    (1327, 2),
    (1328, 2),
    (1329, 2),
    (1330, 2) AS new
ON DUPLICATE KEY UPDATE role_id = new.role_id;

-- 15 个科室：description 写清主要诊疗范围，供大模型做科室匹配（301/302 顺便补全描述）
INSERT INTO base_department (id, code, name, description) VALUES
    (301, 'GP',     '全科门诊',   '常见病、多发病的首诊与慢病随访；感冒发热、乏力、血压血糖复查、健康咨询，不确定挂哪个科时先来这里'),
    (302, 'CARD',   '心血管内科', '高血压、冠心病、心绞痛、心律失常、心力衰竭、血脂异常；胸闷胸痛、心悸、活动后气短'),
    (303, 'RESP',   '呼吸内科',   '咳嗽咳痰、发热、哮喘、慢阻肺、肺炎、肺结节、支气管炎；长期吸烟者筛查与呼吸道慢病管理'),
    (304, 'GASTRO', '消化内科',   '反酸烧心、腹痛腹胀、恶心呕吐、腹泻便秘、胃炎胃溃疡、肝胆疾病、肠易激综合征'),
    (305, 'NEURO',  '神经内科',   '头痛、头晕眩晕、失眠、肢体麻木无力、面瘫、脑血管病（脑梗/脑出血）二级预防、帕金森病、癫痫'),
    (306, 'ENDO',   '内分泌科',   '血糖异常与糖尿病、甲状腺结节/甲亢/甲减、肥胖、高尿酸痛风、骨质疏松、月经紊乱相关内分泌问题'),
    (307, 'SURG',   '普外科',     '腹痛急腹症、胆囊结石、疝气、阑尾炎、甲状腺及乳腺肿块、体表肿物、术后换药拆线'),
    (308, 'ORTHO',  '骨科',       '颈肩腰腿痛、关节疼痛、腰椎间盘突出、骨折与扭伤、运动损伤、骨质疏松、足踝疼痛'),
    (309, 'PED',    '儿科',       '儿童发热咳嗽、腹泻呕吐、皮疹、生长发育迟缓、营养与喂养问题、疫苗与儿保咨询'),
    (310, 'DERM',   '皮肤科',     '皮疹瘙痒、湿疹、荨麻疹、痤疮、脱发、色斑、真菌感染（癣、脚气）、疣与皮肤肿物'),
    (311, 'ENT',    '耳鼻喉科',   '鼻塞流涕、过敏性鼻炎、鼻窦炎、咽痛扁桃体炎、中耳炎、耳鸣听力下降、打鼾与声音嘶哑'),
    (312, 'OPH',    '眼科',       '眼红眼痒、干眼、结膜炎、视力下降、白内障、青光眼、飞蚊症、儿童近视与验光'),
    (313, 'DENT',   '口腔科',     '牙痛、龋齿、牙髓炎、牙周炎牙龈出血、口腔溃疡、智齿拔除、缺牙修复与种植咨询'),
    (314, 'TCM',    '中医科',     '体质调理、脾胃虚弱、失眠、慢性疲劳、颈肩腰腿痛、咳嗽久不愈、月经不调；中药与针灸推拿'),
    (315, 'REHAB',  '康复医学科', '术后康复、骨折后功能训练、卒中后偏瘫与吞咽障碍、运动损伤恢复、颈腰痛理疗与体态矫正') AS new
ON DUPLICATE KEY UPDATE
    code = new.code,
    name = new.name,
    description = new.description;

-- 30 名医生：每科室 2 名，同科室两人擅长方向互补（供个性化推荐）
INSERT INTO base_doctor (id, user_id, department_id, name, title, specialty) VALUES
    (204, 1304, 302, '李文涛', '副主任医师', '冠心病介入治疗、心律失常与支架术后随访'),
    (205, 1305, 303, '赵敏', '主治医师', '慢性咳嗽、支气管哮喘、慢阻肺长期管理'),
    (206, 1306, 303, '周立新', '副主任医师', '肺结节评估、肺部感染、支气管镜检查'),
    (207, 1307, 304, '陈晓峰', '主治医师', '反酸烧心、胃炎胃溃疡、幽门螺杆菌根除'),
    (208, 1308, 304, '刘颖', '副主任医师', '慢性肝病、脂肪肝、肠易激综合征与便秘'),
    (209, 1309, 305, '孙浩', '主治医师', '头痛、眩晕、失眠与焦虑相关躯体症状'),
    (210, 1310, 305, '何静', '副主任医师', '脑梗死二级预防、帕金森病、记忆力下降'),
    (211, 1311, 306, '郑凯', '主治医师', '2 型糖尿病、甲状腺结节与甲亢甲减'),
    (212, 1312, 306, '林芳', '副主任医师', '骨质疏松、肥胖与代谢综合征、痛风'),
    (213, 1313, 307, '高鹏', '主治医师', '胆囊结石、疝气、阑尾炎等腹部微创手术'),
    (214, 1314, 307, '徐磊', '副主任医师', '甲状腺与乳腺肿块、体表肿物切除'),
    (215, 1315, 308, '马超', '主治医师', '颈肩腰腿痛、腰椎间盘突出、运动损伤'),
    (216, 1316, 308, '吴倩', '副主任医师', '膝髋关节退变、骨折后康复、足踝疼痛'),
    (217, 1317, 309, '邓雪', '主治医师', '儿童发热咳嗽、腹泻、常见感染性疾病'),
    (218, 1318, 309, '曹阳', '副主任医师', '儿童生长发育迟缓、营养不良、儿保咨询'),
    (219, 1319, 310, '冯佳', '主治医师', '湿疹、荨麻疹、过敏性皮炎与瘙痒症'),
    (220, 1320, 310, '蒋楠', '副主任医师', '痤疮、脱发、色斑与皮肤肿物'),
    (221, 1321, 311, '韩雪松', '主治医师', '过敏性鼻炎、鼻窦炎、咽炎与扁桃体炎'),
    (222, 1322, 311, '秦岚', '副主任医师', '中耳炎、耳鸣、听力下降、打鼾与声嘶'),
    (223, 1323, 312, '顾明', '主治医师', '干眼、结膜炎、视疲劳与儿童近视防控'),
    (224, 1324, 312, '卢静', '副主任医师', '白内障、青光眼、眼底病筛查'),
    (225, 1325, 313, '沈立', '主治医师', '龋齿充填、牙髓炎根管治疗、智齿拔除'),
    (226, 1326, 313, '白露', '副主任医师', '牙周病、缺牙修复与种植咨询'),
    (227, 1327, 314, '岳彤', '主治医师', '脾胃调理、失眠、慢性疲劳的中药与针灸'),
    (228, 1328, 314, '温海', '副主任医师', '颈肩腰腿痛、亚健康体质调理、推拿'),
    (229, 1329, 315, '唐宁', '主治医师', '运动损伤、术后功能训练、颈腰痛理疗'),
    (230, 1330, 315, '费阳', '副主任医师', '卒中后偏瘫、吞咽障碍、骨折后康复') AS new
ON DUPLICATE KEY UPDATE
    user_id = new.user_id,
    department_id = new.department_id,
    name = new.name,
    title = new.title,
    specialty = new.specialty;

-- 排班：401-404 由 008 提供，本脚本从 405 起。
-- 每名医生一个上午班 + 一个下午班，分布在未来 1-7 天；另外给“今天”留 3 条用于验证时段截止规则。
-- 405-407 为今天的对照班次：405 上午（11:30 后过期，查询端应隐藏）、406 下午（16:30 前可约）、
-- 407 呼吸内科上午（同样会过期），用来验证“同一天上午的号下午查不到”。
INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota) VALUES
    (405, 201, 301, CURDATE(), 'MORNING',   10, 5),
    (406, 201, 301, CURDATE(), 'AFTERNOON',  8, 8),
    (407, 205, 303, CURDATE(), 'MORNING',    6, 3),
    (408, 204, 302, CURDATE() + INTERVAL 1 DAY, 'MORNING', 8, 7),
    (409, 204, 302, CURDATE() + INTERVAL 4 DAY, 'AFTERNOON', 6, 5),
    (410, 205, 303, CURDATE() + INTERVAL 2 DAY, 'MORNING', 10, 8),
    (411, 205, 303, CURDATE() + INTERVAL 5 DAY, 'AFTERNOON', 8, 6),
    (412, 206, 303, CURDATE() + INTERVAL 3 DAY, 'MORNING', 12, 9),
    (413, 206, 303, CURDATE() + INTERVAL 6 DAY, 'AFTERNOON', 10, 7),
    (414, 207, 304, CURDATE() + INTERVAL 4 DAY, 'MORNING', 8, 4),
    (415, 207, 304, CURDATE() + INTERVAL 7 DAY, 'AFTERNOON', 12, 11),
    (416, 208, 304, CURDATE() + INTERVAL 5 DAY, 'MORNING', 5, 0),
    (417, 208, 304, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON', 6, 4),
    (418, 209, 305, CURDATE() + INTERVAL 6 DAY, 'MORNING', 12, 10),
    (419, 209, 305, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 8, 5),
    (420, 210, 305, CURDATE() + INTERVAL 7 DAY, 'MORNING', 4, 1),
    (421, 210, 305, CURDATE() + INTERVAL 3 DAY, 'AFTERNOON', 10, 9),
    (422, 211, 306, CURDATE() + INTERVAL 1 DAY, 'MORNING', 10, 6),
    (423, 211, 306, CURDATE() + INTERVAL 4 DAY, 'AFTERNOON', 12, 10),
    (424, 212, 306, CURDATE() + INTERVAL 2 DAY, 'MORNING', 12, 11),
    (425, 212, 306, CURDATE() + INTERVAL 5 DAY, 'AFTERNOON', 6, 3),
    (426, 213, 307, CURDATE() + INTERVAL 3 DAY, 'MORNING', 8, 6),
    (427, 213, 307, CURDATE() + INTERVAL 6 DAY, 'AFTERNOON', 8, 7),
    (428, 214, 307, CURDATE() + INTERVAL 4 DAY, 'MORNING', 10, 7),
    (429, 214, 307, CURDATE() + INTERVAL 7 DAY, 'AFTERNOON', 10, 8),
    (430, 215, 308, CURDATE() + INTERVAL 5 DAY, 'MORNING', 12, 8),
    (431, 215, 308, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON', 12, 9),
    (432, 216, 308, CURDATE() + INTERVAL 6 DAY, 'MORNING', 8, 7),
    (433, 216, 308, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 6, 5),
    (434, 217, 309, CURDATE() + INTERVAL 7 DAY, 'MORNING', 5, 0),
    (435, 217, 309, CURDATE() + INTERVAL 3 DAY, 'AFTERNOON', 8, 6),
    (436, 218, 309, CURDATE() + INTERVAL 1 DAY, 'MORNING', 12, 9),
    (437, 218, 309, CURDATE() + INTERVAL 4 DAY, 'AFTERNOON', 10, 7),
    (438, 219, 310, CURDATE() + INTERVAL 2 DAY, 'MORNING', 8, 4),
    (439, 219, 310, CURDATE() + INTERVAL 5 DAY, 'AFTERNOON', 1, 1),
    (440, 220, 310, CURDATE() + INTERVAL 3 DAY, 'MORNING', 10, 9),
    (441, 220, 310, CURDATE() + INTERVAL 6 DAY, 'AFTERNOON', 6, 4),
    (442, 221, 311, CURDATE() + INTERVAL 4 DAY, 'MORNING', 12, 10),
    (443, 221, 311, CURDATE() + INTERVAL 7 DAY, 'AFTERNOON', 8, 5),
    (444, 222, 311, CURDATE() + INTERVAL 5 DAY, 'MORNING', 8, 5),
    (445, 222, 311, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON', 10, 9),
    (446, 223, 312, CURDATE() + INTERVAL 6 DAY, 'MORNING', 10, 6),
    (447, 223, 312, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 12, 10),
    (448, 224, 312, CURDATE() + INTERVAL 7 DAY, 'MORNING', 12, 11),
    (449, 224, 312, CURDATE() + INTERVAL 3 DAY, 'AFTERNOON', 6, 3),
    (450, 225, 313, CURDATE() + INTERVAL 1 DAY, 'MORNING', 8, 6),
    (451, 225, 313, CURDATE() + INTERVAL 4 DAY, 'AFTERNOON', 8, 7),
    (452, 226, 313, CURDATE() + INTERVAL 2 DAY, 'MORNING', 5, 0),
    (453, 226, 313, CURDATE() + INTERVAL 5 DAY, 'AFTERNOON', 10, 8),
    (454, 227, 314, CURDATE() + INTERVAL 3 DAY, 'MORNING', 12, 8),
    (455, 227, 314, CURDATE() + INTERVAL 6 DAY, 'AFTERNOON', 12, 9),
    (456, 228, 314, CURDATE() + INTERVAL 4 DAY, 'MORNING', 8, 7),
    (457, 228, 314, CURDATE() + INTERVAL 7 DAY, 'AFTERNOON', 3, 1),
    (458, 229, 315, CURDATE() + INTERVAL 5 DAY, 'MORNING', 10, 8),
    (459, 229, 315, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON', 8, 6),
    (460, 230, 315, CURDATE() + INTERVAL 6 DAY, 'MORNING', 12, 9),
    (461, 230, 315, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 10, 7) AS new
ON DUPLICATE KEY UPDATE
    doctor_id = new.doctor_id,
    department_id = new.department_id,
    visit_date = new.visit_date,
    time_slot = new.time_slot,
    quota = new.quota,
    remaining_quota = new.remaining_quota;