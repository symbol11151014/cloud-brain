-- 010_seed_joint_demo_schedule.sql
-- 维护方：第一组（公共基础服务）　轮次：三组联合联调 / 答辩演示补样
-- 内容：在 008 / 009 基线之上补充联调排班样本，覆盖：
--   · 当天上午、下午、晚间正常有号；
--   · 当天晚间满号（remaining_quota = 0）；
--   · 当天晚间仅剩一号（remaining_quota = 1）；
--   · 未来日期正常可约。
--
-- 独立预留 ID 段：501-510。
--   · 不与 008（401-404）、009（405-461）冲突，也不在 009 复位段内；
--     009 的 @demo_refresh 只删除 405-461，不会清理本段；
--   · 不新增账号、医生、科室，医生 / 科室沿用 201-230 / 301-315。
--
-- 重复执行语义（安全补缺，不复位）：
--   1. 排班一律 INSERT IGNORE。已存在的行（含已扣减的余号、已被挂号引用的日期）
--      一律不更新，重跑不会把余号复位、不会改动已有排班日期；
--   2. 本脚本不删除任何行、不重置数据库；只补库里缺的样本行；
--   3. 日期用 CURDATE() / INTERVAL 动态生成，后续重复演示时落在当天及之后窗口。
--
-- 时段截止规则（与 09 / 11 文档一致，运行时由 ScheduleTimeRule 校验，脚本只落数据）：
--   MORNING 当天 11:30 截止，AFTERNOON 当天 16:30 截止，EVENING 当天 20:30 截止；
--   过去日期与未知时段视为已过期。脚本不写入过去日期。
SET NAMES utf8mb4;

-- 501 当天上午有号；502 当天下午有号；503 当天晚间有号
-- 504 当天晚间满号；505 当天晚间仅剩一号
-- 506-510 未来日期可约（+1 / +2 / +3 天）
INSERT IGNORE INTO base_schedule
    (id, doctor_id, department_id, visit_date, time_slot, quota, remaining_quota)
VALUES
    (501, 202, 301, CURDATE(),           'MORNING',   10, 6),
    (502, 202, 301, CURDATE(),           'AFTERNOON',  8, 5),
    (503, 205, 303, CURDATE(),           'EVENING',    8, 4),
    (504, 212, 306, CURDATE(),           'EVENING',    6, 0),
    (505, 216, 308, CURDATE(),           'EVENING',    4, 1),
    (506, 203, 302, CURDATE() + INTERVAL 1 DAY, 'MORNING',   8, 6),
    (507, 203, 302, CURDATE() + INTERVAL 1 DAY, 'AFTERNOON', 6, 4),
    (508, 207, 304, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 8, 5),
    (509, 215, 308, CURDATE() + INTERVAL 2 DAY, 'AFTERNOON', 10, 7),
    (510, 219, 310, CURDATE() + INTERVAL 3 DAY, 'EVENING',   6, 3);

-- 执行结果回显：按联调场景分组核对
SELECT s.id AS scheduleId,
       s.doctor_id,
       d.name AS doctor,
       s.department_id,
       dp.name AS department,
       s.visit_date,
       s.time_slot,
       s.quota,
       s.remaining_quota,
       CASE
           WHEN s.visit_date = CURDATE() AND s.time_slot = 'MORNING'  THEN '当天上午有号'
           WHEN s.visit_date = CURDATE() AND s.time_slot = 'AFTERNOON' THEN '当天下午有号'
           WHEN s.visit_date = CURDATE() AND s.time_slot = 'EVENING' AND s.remaining_quota > 1 THEN '当天晚间有号'
           WHEN s.visit_date = CURDATE() AND s.time_slot = 'EVENING' AND s.remaining_quota = 0 THEN '当天晚间满号'
           WHEN s.visit_date = CURDATE() AND s.time_slot = 'EVENING' AND s.remaining_quota = 1 THEN '当天晚间仅剩一号'
           ELSE '未来日期可约'
       END AS scenario
  FROM base_schedule s
  JOIN base_doctor d ON d.id = s.doctor_id
  JOIN base_department dp ON dp.id = s.department_id
 WHERE s.id BETWEEN 501 AND 510
 ORDER BY s.id;
