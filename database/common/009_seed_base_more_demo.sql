-- 009_seed_base_more_demo.sql
-- 维护方：第一组（公共基础服务）　轮次：第二轮（AI 核心 / Tool Calling 联调）
-- 内容：在 008 的基础上增量扩充演示数据，供 AI 科室匹配、医生推荐、排班与余号工具调用使用。
--       不改 008，也不改任何已合并脚本；只动演示编号段：账号 1304-1330、科室 303-315、
--       医生 204-230、排班 405-461。
-- 规模：科室 10 → 15、医生 20 → 30、排班 40 → 61（今天到 +7 天）、账号 23 → 33。
--
-- 重复执行的语义（重要）：
--   1. 科室 / 医生 / 账号：ON DUPLICATE KEY UPDATE 只刷新文案字段（名称、职称、擅长、简介、口令摘要），
--      不改编号、不改关联，重跑安全。
--   2. 排班：INSERT IGNORE。**已存在的排班行一律不更新**，因此隔天重跑
--        · 不会把已经扣减的号源复位（remaining_quota 保持现状）
--        · 不会改动已被挂号引用的排班日期（visit_date 保持现状）
--      只补库里缺的行（例如别人只跑了 008 没跑 009）。
--   3. 需要把演示段排班“重置到今天到 +7 天窗口、余号复位成预设形态”时，必须显式声明：
--        SET @demo_refresh := 1;
--        SOURCE .../009_seed_base_more_demo.sql;
--      该模式只会删除本脚本独占的 405-461 这 57 条演示排班再重写，
--      不会碰 462 及以后（其它组新增 / 自动增长）的排班。
--   4. 复位前引用保护（重要）：triage_registration.schedule_id **没有**指向 base_schedule 的外键
--      （见 database/triage/004_registration.sql），所以不能靠外键兜底。脚本在删除前会自己统计
--      405-461 中被挂号记录引用的排班条数：
--        · 有引用 → 拒绝整段复位，只打印明确提示，一行都不删（其余 INSERT IGNORE 照常补缺）
--        · 无引用 → 正常删除重写
--      triage_registration 属于另一个模块，分三种情况：
--        · 表不存在（只建 common 的新库）→ 允许初始化，按“无引用”处理
--        · 表存在且有 schedule_id 列 → 按上面统计结果判断
--        · 表存在但缺 schedule_id 列 → 视为表结构漂移，**一律拒绝复位**（fail-closed），
--          因为这时无法判断引用关系，宁可不动数据
--   5. 复位开关一次性：脚本一进来就把 @demo_refresh 读入 @demo_refresh_run 并立即清零，
--      中途任何语句失败都不会留下“下次再跑又删一遍”的残留标记。
--   6. 执行时机：复位会删排班再重写，必须**先停业务服务**（应用/前端不再发起挂号）再执行，
--      否则并发挂号可能读到已被删除的排班，或挂号在删除与重写之间插入。
-- 演示 ID 段约定（重要）：
--   本脚本独占 排班 405-461；账号 1304-1330；科室 303-315；医生 204-230。
--   462 及以后的排班 ID 留给其它组新增和 AUTO_INCREMENT，任何复位动作都不得越过 461。
-- 号源形态（固定保留，供联调断言）：
--   满号 remaining=0（402/416/434/452）、只剩一号 remaining=1（403/420/439/457）、
--   其余正常有号；405-407 是“今天”的对照班次，用于验证时段截止规则。
SET NAMES utf8mb4;

-- 复位开关：先读取再清零（一次性）；默认 0 = 安全模式（只补缺）
SET @demo_refresh_run := IFNULL(@demo_refresh, 0);
SET @demo_refresh := 0;

-- 复位前保护性检查 1：triage_registration 表是否已建（只建 common 的空库里没有这张表）
SET @triage_ready := (
    SELECT COUNT(*) FROM information_schema.TABLES
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'triage_registration');
-- 保护性检查 2：表里是否有 schedule_id 列（防御其它组改列名）
SET @triage_has_schedule := (
    SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'triage_registration'
       AND COLUMN_NAME = 'schedule_id');

-- 结构漂移：表已存在但缺 schedule_id 列 → 无法判断引用关系，按失败即安全（fail-closed）处理，
-- 一律拒绝复位；只有“表根本不存在”（只建 common 的新库）才允许继续初始化。
SET @triage_schema_drift := IF(@triage_ready = 1 AND @triage_has_schedule = 0, 1, 0);

-- 统计 405-461 中被挂号引用的排班条数；表不存在或结构漂移时按 0 处理（动态 SQL，避免静态引用报错）
SET @demo_referenced := 0;
SET @sql := IF(@demo_refresh_run = 1 AND @triage_ready = 1 AND @triage_has_schedule = 1,
    'SET @demo_referenced := (SELECT COUNT(*) FROM triage_registration WHERE schedule_id BETWEEN 405 AND 461)',
    'SET @demo_referenced := 0');
PREPARE demo_stmt FROM @sql;
EXECUTE demo_stmt;
DEALLOCATE PREPARE demo_stmt;

-- 先打印判定结果，再决定动不动数据
SELECT CASE
    WHEN @demo_refresh_run = 0
        THEN '安全模式：只补缺，未删除任何排班'
    WHEN @triage_schema_drift = 1
        THEN '已拒绝复位：triage_registration 已存在但缺少 schedule_id 列（表结构可能已被改动），'
             '无法判断排班引用关系，为避免误删，本次未删除任何排班；请先核对表结构后再决定是否复位'
    WHEN @demo_referenced > 0
        THEN CONCAT('已拒绝复位：405-461 中有 ', @demo_referenced,
                    ' 条排班已被挂号记录引用（triage_registration.schedule_id），本次未删除任何排班；'
                    '请先处理这些挂号记录，或改用安全模式（不设 @demo_refresh）')
    ELSE '复位模式：405-461 未被挂号引用，允许删除并按今天窗口重写'
  END AS refresh_decision;

-- 只有「复位模式 + 表结构正常 + 未被任何挂号引用」才清空演示段排班；其余情况不删任何行
SET @sql := IF(@demo_refresh_run = 1 AND @triage_schema_drift = 0 AND @demo_referenced = 0,
    'DELETE FROM base_schedule WHERE id BETWEEN 405 AND 461',
    'DO 0');
PREPARE demo_stmt FROM @sql;
EXECUTE demo_stmt;
DEALLOCATE PREPARE demo_stmt;
-- 口令与 008 一致：demo-only 的 BCrypt 摘要，全部演示账号共用
INSERT INTO sys_user (id, username, password_hash, enabled) VALUES
    (1304, 'cardio_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1305, 'resp_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1306, 'resp_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1307, 'gastro_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1308, 'gastro_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1309, 'neuro_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1310, 'neuro_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1311, 'endo_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1312, 'endo_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1313, 'surg_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1314, 'surg_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1315, 'ortho_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1316, 'ortho_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1317, 'ped_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1318, 'ped_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1319, 'derm_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1320, 'derm_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1321, 'ent_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1322, 'ent_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1323, 'oph_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1324, 'oph_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1325, 'dent_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1326, 'dent_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1327, 'tcm_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1328, 'tcm_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1329, 'rehab_doctor1', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1),
    (1330, 'rehab_doctor2', '$2a$10$H0wEROJvHVuaO3/SftTpBuvYjtmbJiNbi8GXNwtVeINIZH4Hz/hTy', 1) AS new
ON DUPLICATE KEY UPDATE
    username = new.username,
    password_hash = new.password_hash,
    enabled = new.enabled;

INSERT IGNORE INTO sys_user_role (user_id, role_id) VALUES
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
    (1330, 2);

-- 301/302 只补详细简介（不动 008 的编号与 code）；303-315 是本轮新增科室
INSERT INTO base_department (id, code, name, description) VALUES
    (301, 'GP', '全科门诊', '常见病、多发病的首诊与慢病随访；感冒发热、乏力、血压血糖复查、健康咨询，不确定挂哪个科时先来这里'),
    (302, 'CARD', '心血管内科', '高血压、冠心病、心绞痛、心律失常、心力衰竭、血脂异常；胸闷胸痛、心悸、活动后气短'),
    (303, 'RESP', '呼吸内科', '咳嗽咳痰、发热、哮喘、慢阻肺、肺炎、肺结节、支气管炎；长期吸烟者筛查与呼吸道慢病管理'),
    (304, 'GASTRO', '消化内科', '反酸烧心、腹痛腹胀、恶心呕吐、腹泻便秘、胃炎胃溃疡、肝胆疾病、肠易激综合征'),
    (305, 'NEURO', '神经内科', '头痛、头晕眩晕、失眠、肢体麻木无力、面瘫、脑血管病（脑梗/脑出血）二级预防、帕金森病、癫痫'),
    (306, 'ENDO', '内分泌科', '血糖异常与糖尿病、甲状腺结节/甲亢/甲减、肥胖、高尿酸痛风、骨质疏松、月经紊乱相关内分泌问题'),
    (307, 'SURG', '普外科', '腹痛急腹症、胆囊结石、疝气、阑尾炎、甲状腺及乳腺肿块、体表肿物、术后换药拆线'),
    (308, 'ORTHO', '骨科', '颈肩腰腿痛、关节疼痛、腰椎间盘突出、骨折与扭伤、运动损伤、骨质疏松、足踝疼痛'),
    (309, 'PED', '儿科', '儿童发热咳嗽、腹泻呕吐、皮疹、生长发育迟缓、营养与喂养问题、疫苗与儿保咨询'),
    (310, 'DERM', '皮肤科', '皮疹瘙痒、湿疹、荨麻疹、痤疮、脱发、色斑、真菌感染（癣、脚气）、疣与皮肤肿物'),
    (311, 'ENT', '耳鼻喉科', '鼻塞流涕、过敏性鼻炎、鼻窦炎、咽痛扁桃体炎、中耳炎、耳鸣听力下降、打鼾与声音嘶哑'),
    (312, 'OPH', '眼科', '眼红眼痒、干眼、结膜炎、视力下降、白内障、青光眼、飞蚊症、儿童近视与验光'),
    (313, 'DENT', '口腔科', '牙痛、龋齿、牙髓炎、牙周炎牙龈出血、口腔溃疡、智齿拔除、缺牙修复与种植咨询'),
    (314, 'TCM', '中医科', '体质调理、脾胃虚弱、失眠、慢性疲劳、颈肩腰腿痛、咳嗽久不愈、月经不调；中药与针灸推拿'),
    (315, 'REHAB', '康复医学科', '术后康复、骨折后功能训练、卒中后偏瘫与吞咽障碍、运动损伤恢复、颈腰痛理疗与体态矫正') AS new
ON DUPLICATE KEY UPDATE
    name = new.name,
    description = new.description;

-- 204-230 本轮新增，每个科室 2 名，同科室两人擅长互补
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
    department_id = new.department_id,
    name = new.name,
    title = new.title,
    specialty = new.specialty;

-- 排班 405-461：INSERT IGNORE —— 已存在的行（含已扣减的余号、已有挂号引用的日期）一律不动，
-- 只补库里缺的行。需要把演示段整体重置到今天窗口时，先 SET @demo_refresh := 1 再执行本脚本。
INSERT IGNORE INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota) VALUES
    (405, 201, 301, CURDATE(), 'MORNING', 10, 5),
    (406, 201, 301, CURDATE(), 'AFTERNOON', 8, 8),
    (407, 205, 303, CURDATE(), 'MORNING', 6, 3),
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
    (461, 230, 315, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 10, 7);

-- 执行结果回显（方便确认是「补缺」还是「重置」）
SELECT CONCAT('009 done / 模式=', IF(@demo_refresh_run = 1, 'refresh', 'safe'),
              ' / 被挂号引用=', @demo_referenced,
              ' / 演示段排班 ', COUNT(*), ' 条') AS result
  FROM base_schedule WHERE id BETWEEN 405 AND 461;

