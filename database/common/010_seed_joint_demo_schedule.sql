-- 010_seed_joint_demo_schedule.sql
-- 维护方：第一组（公共基础服务）　轮次：三组联合联调 / 答辩演示补样
-- 内容：在 008 / 009 基线之上按「实际日期」补充联调排班样本，覆盖：
--   · 当天上午、下午、晚间正常有号；当天晚间满号；当天晚间仅剩一号；未来日期正常可约。
--
-- 动态补样语义（隔天重跑也能补齐当天样本，不依赖固定编号常驻）：
--   1. 目标日期按执行日动态生成（@seed_today，默认 CURDATE()；测试可用会话变量
--      @demo_today 模拟“隔天执行”，生产环境不要设置该变量）；
--   2. 样本按自然键 (doctor_id, visit_date, time_slot) 判断缺失，已存在的行一律不更新：
--      不复位已扣减的余号、不改已有排班日期、不动已被挂号记录引用的行；
--   3. 本脚本不删除任何行、不重置数据库；样本 ID 由日期 + 场景号确定性派生，
--      跨天补样不会复用旧 ID、也不会与其它组数据冲突；
--   4. 本段不在 009 复位段（405-461）内，009 的 @demo_refresh 不会清理本段。
--
-- 预留 ID 段：60000 起，schedule_id = 60000 + TO_DAYS(visit_date) * 10 + 场景号(1-10)。
-- 与 008/009 的 401-461、其它组 AUTO_INCREMENT 区间互不重叠。
--
-- 时段截止规则（运行时由 ScheduleTimeRule 校验，脚本只落数据）：
--   MORNING 11:30、AFTERNOON 16:30、EVENING 20:30；过去日期 / 未知时段视为已过期。
--   自检结果按「日期 + 时段截止时间 + 实际余号」判定实际状态，过期 / 满号不会标成可约。
SET NAMES utf8mb4;

-- 测试钩子：@demo_today 仅用于测试模拟隔天执行；生产留空，默认执行当天
SET @seed_today := IFNULL(@demo_today, CURDATE());

-- 场景清单：场景号 / 医生 / 科室 / 偏移天数 / 时段 / 总号源 / 剩余号源 / 预设形态
DROP TEMPORARY TABLE IF EXISTS tmp_010_seed;
CREATE TEMPORARY TABLE tmp_010_seed (
    scenario_no    INT          NOT NULL,
    doctor_id       BIGINT       NOT NULL,
    department_id   BIGINT       NOT NULL,
    visit_date      DATE         NOT NULL,
    time_slot       VARCHAR(32)  NOT NULL,
    quota           INT          NOT NULL,
    remaining_quota INT         NOT NULL,
    preset_kind     VARCHAR(16) NOT NULL,
    schedule_id     BIGINT       NOT NULL,
    PRIMARY KEY (scenario_no)
);

INSERT INTO tmp_010_seed
    (scenario_no, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota, preset_kind, schedule_id)
SELECT src.scenario_no, src.doctor_id, src.department_id,
       DATE_ADD(@seed_today, INTERVAL src.offset_days DAY) AS visit_date,
       src.time_slot, src.quota, src.remaining_quota, src.preset_kind,
       60000 + TO_DAYS(DATE_ADD(@seed_today, INTERVAL src.offset_days DAY)) * 10 + src.scenario_no AS schedule_id
FROM (
    SELECT 1  AS scenario_no, 202 AS doctor_id, 301 AS department_id, 0 AS offset_days, 'MORNING'   AS time_slot, 10 AS quota, 6 AS remaining_quota, 'available' AS preset_kind UNION ALL
    SELECT 2,  202, 301, 0, 'AFTERNOON',  8,  5, 'available' UNION ALL
    SELECT 3,  205, 303, 0, 'EVENING',   8,  4, 'available' UNION ALL
    SELECT 4,  212, 306, 0, 'EVENING',   6,  0, 'full'      UNION ALL
    SELECT 5,  216, 308, 0, 'EVENING',   4,  1, 'last_one'  UNION ALL
    SELECT 6,  203, 302, 1, 'EVENING',   8,  6, 'available' UNION ALL
    SELECT 7,  203, 302, 1, 'AFTERNOON', 6,  4, 'available' UNION ALL
    SELECT 8,  207, 304, 2, 'AFTERNOON', 8,  5, 'available' UNION ALL
    SELECT 9,  215, 308, 2, 'AFTERNOON', 10, 7, 'available' UNION ALL
    SELECT 10, 219, 310, 3, 'EVENING',   6,  3, 'available'
) src;

-- 插入前快照：记录执行前已存在的自然键，自检据此区分本次落库(SEEDED)与已有基线行(PRE_EXISTING)
DROP TEMPORARY TABLE IF EXISTS tmp_010_existing;
CREATE TEMPORARY TABLE tmp_010_existing (
    doctor_id    BIGINT      NOT NULL,
    visit_date   DATE        NOT NULL,
    time_slot    VARCHAR(32) NOT NULL,
    PRIMARY KEY (doctor_id, visit_date, time_slot)
);
INSERT INTO tmp_010_existing (doctor_id, visit_date, time_slot)
SELECT DISTINCT doctor_id, visit_date, time_slot FROM base_schedule;

-- 安全补缺：自然键已存在 → 跳过（不更新余号 / 日期）；派生 ID 已被其它行占用 → 跳过并在自检报冲突
INSERT INTO base_schedule (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota)
SELECT p.schedule_id, p.doctor_id, p.department_id, p.visit_date, p.time_slot, p.quota, p.remaining_quota
  FROM tmp_010_seed p
 WHERE NOT EXISTS (
        SELECT 1 FROM base_schedule s
         WHERE s.doctor_id = p.doctor_id AND s.visit_date = p.visit_date AND s.time_slot = p.time_slot)
   AND NOT EXISTS (
        SELECT 1 FROM base_schedule s WHERE s.id = p.schedule_id);

-- 自检：预设场景 vs 实际可约状态。seed_state 说明：
--   SEEDED       本次落库；PRE_EXISTING 自然键已有基线行（跳过，未改动）；
--   ID_CONFLICT 派生 ID 被其它业务行占用；若 ID 占用与自然键命中同时存在，同样判冲突；
--   MISSING 自检后仍缺失。
-- 取值优先自然键命中的真实行 sn，其次预设 ID 命中行 s；actual_status 按真实行的日期、时段截止、余号实时判定。
SELECT p.scenario_no,
       p.schedule_id AS preset_schedule_id,
       COALESCE(sn.id, s.id) AS schedule_id,
       p.doctor_id,
       d.name AS doctor,
       p.department_id,
       dp.name AS department,
       p.visit_date,
       p.time_slot,
       p.quota,
       p.remaining_quota AS preset_remaining,
       COALESCE(sn.remaining_quota, s.remaining_quota) AS actual_remaining,
       CASE
           WHEN s.id IS NULL AND sn.id IS NULL THEN 'MISSING'
           WHEN s.id IS NOT NULL AND sn.id IS NOT NULL AND s.id <> sn.id THEN 'ID_CONFLICT'
           WHEN ex.doctor_id IS NOT NULL THEN 'PRE_EXISTING'
           WHEN s.id IS NOT NULL AND sn.id IS NULL THEN 'ID_CONFLICT'
           WHEN s.id IS NOT NULL THEN 'SEEDED'
           ELSE 'ID_CONFLICT'
       END AS seed_state,
       CASE
           WHEN COALESCE(sn.id, s.id) IS NULL THEN '-'
           WHEN COALESCE(sn.visit_date, s.visit_date) < @seed_today
             OR (COALESCE(sn.visit_date, s.visit_date) = @seed_today AND CURTIME() >
                 CASE p.time_slot
                     WHEN 'MORNING'   THEN '11:30:00'
                     WHEN 'AFTERNOON' THEN '16:30:00'
                     WHEN 'EVENING'   THEN '20:30:00'
                 END)
               THEN '已过期'
           WHEN COALESCE(sn.remaining_quota, s.remaining_quota) = 0 THEN '已满号'
           WHEN COALESCE(sn.remaining_quota, s.remaining_quota) = 1 THEN '仅剩一号'
           ELSE '可约'
       END AS actual_status,
       p.preset_kind,
       CASE
           WHEN COALESCE(sn.id, s.id) IS NULL THEN 'N/A'
           WHEN p.preset_kind = 'full'      AND COALESCE(sn.remaining_quota, s.remaining_quota) = 0 THEN 'MATCH'
           WHEN p.preset_kind = 'last_one'  AND COALESCE(sn.remaining_quota, s.remaining_quota) = 1 THEN 'MATCH'
           WHEN p.preset_kind = 'available' AND COALESCE(sn.remaining_quota, s.remaining_quota) > 0 THEN 'MATCH'
           ELSE 'MISMATCH'
       END AS preset_match
  FROM tmp_010_seed p
  LEFT JOIN base_schedule s  ON s.id = p.schedule_id
  LEFT JOIN base_schedule sn ON sn.doctor_id = p.doctor_id AND sn.visit_date = p.visit_date AND sn.time_slot = p.time_slot
  LEFT JOIN tmp_010_existing ex ON ex.doctor_id = p.doctor_id AND ex.visit_date = p.visit_date AND ex.time_slot = p.time_slot
  LEFT JOIN base_doctor d ON d.id = p.doctor_id
  LEFT JOIN base_department dp ON dp.id = p.department_id
 ORDER BY p.scenario_no;

-- 冲突 / 遗漏显式报错：ID 占用冲突、ID 与自然键双重占用、或场景未落库，不静默遗漏必要样本
SET @seed_bad := (
    SELECT COUNT(*)
      FROM tmp_010_seed p
      LEFT JOIN base_schedule s  ON s.id = p.schedule_id
      LEFT JOIN base_schedule sn ON sn.doctor_id = p.doctor_id AND sn.visit_date = p.visit_date AND sn.time_slot = p.time_slot
     WHERE (s.id IS NULL AND sn.id IS NULL)
        OR (s.id IS NOT NULL AND sn.id IS NULL)
        OR (s.id IS NOT NULL AND sn.id IS NOT NULL AND s.id <> sn.id)
);

SET @seed_bad_kind := (
    SELECT GROUP_CONCAT(CONCAT('场景', p.scenario_no, ':',
        CASE WHEN s.id IS NULL AND sn.id IS NULL THEN 'MISSING'
             WHEN s.id IS NOT NULL AND sn.id IS NULL THEN 'ID_CONFLICT'
             WHEN s.id IS NOT NULL AND sn.id IS NOT NULL AND s.id <> sn.id THEN 'ID_CONFLICT' END) SEPARATOR ', ')
      FROM tmp_010_seed p
      LEFT JOIN base_schedule s  ON s.id = p.schedule_id
      LEFT JOIN base_schedule sn ON sn.doctor_id = p.doctor_id AND sn.visit_date = p.visit_date AND sn.time_slot = p.time_slot
     WHERE (s.id IS NULL AND sn.id IS NULL)
        OR (s.id IS NOT NULL AND sn.id IS NULL)
        OR (s.id IS NOT NULL AND sn.id IS NOT NULL AND s.id <> sn.id)
);

SELECT @seed_bad AS missing_or_conflict,
       IF(@seed_bad = 0, '010 补样自检通过：10 个场景均已落库',
          CONCAT('010 补样自检未通过：', @seed_bad, ' 个场景异常（', IFNULL(@seed_bad_kind, '-'),
                 '）；请核对上方自检结果，勿在冲突未处理时用于联调')) AS self_check;

DROP TEMPORARY TABLE IF EXISTS tmp_010_seed;
DROP TEMPORARY TABLE IF EXISTS tmp_010_existing;

-- 仅在存在冲突 / 遗漏时让脚本以非零退出码中断（引用不存在的守卫表，ERROR 1146）；正常补缺时不报错
SET @seed_signal := IF(@seed_bad > 0,
    CONCAT('010 补样自检：', @seed_bad, ' 个场景未落库或存在 ID/唯一键冲突（', IFNULL(@seed_bad_kind, '-'), '）'),
    '');
SELECT @seed_signal AS guard_message;
SET @seed_guard_sql := IF(@seed_bad > 0,
    'SELECT 1 FROM `010_id_conflict_or_missing_guard`',
    'SELECT 1 AS seed_guard_ok');
PREPARE seed_guard_stmt FROM @seed_guard_sql;
EXECUTE seed_guard_stmt;
DEALLOCATE PREPARE seed_guard_stmt;
