-- 900_verify_common.sql
-- 维护方：第一组（公共基础服务）
-- 用途：初始化后的只读自检。不建表、不改数据，可随时执行，输出可直接贴进测试报告。
-- 用法：mysql --protocol=tcp -h 127.0.0.1 -P 3306 -u root -p cloud_hospital < database/common/900_verify_common.sql
-- 判定：每行“结论”列必须为 PASS，出现 FAIL 说明初始化不完整或数据被绕过接口改动过。
SET NAMES utf8mb4;

SELECT 'MySQL 版本 >= 8.0.19（种子脚本使用行别名写法）' AS 检查项,
       '>= 8.0.19' AS 期望,
       VERSION() AS 实际,
       IF(
           CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(), '-', 1), '.', 1) AS UNSIGNED) > 8
           OR (CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(), '-', 1), '.', 1) AS UNSIGNED) = 8
               AND CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(), '-', 1), '.', 2), '.', -1) AS UNSIGNED) > 0)
           OR (CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(), '-', 1), '.', 2), '.', -1) AS UNSIGNED) = 0
               AND CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(SUBSTRING_INDEX(VERSION(), '-', 1), '.', 3), '.', -1) AS UNSIGNED) >= 19),
           'PASS', 'FAIL') AS 结论
UNION ALL
SELECT 'common 七张表齐全', '7',
       CAST(COUNT(*) AS CHAR),
       IF(COUNT(*) = 7, 'PASS', 'FAIL')
FROM information_schema.tables
WHERE table_schema = DATABASE()
  AND table_name IN ('sys_user', 'sys_role', 'sys_user_role', 'base_department',
                     'base_patient', 'base_doctor', 'base_schedule')
UNION ALL
SELECT '演示账号 6 个', '6', CAST(COUNT(*) AS CHAR), IF(COUNT(*) = 6, 'PASS', 'FAIL')
FROM sys_user WHERE id BETWEEN 1201 AND 1303
UNION ALL
SELECT '患者档案 3 条', '3', CAST(COUNT(*) AS CHAR), IF(COUNT(*) = 3, 'PASS', 'FAIL')
FROM base_patient WHERE id BETWEEN 101 AND 103
UNION ALL
SELECT '医生档案 3 条', '3', CAST(COUNT(*) AS CHAR), IF(COUNT(*) = 3, 'PASS', 'FAIL')
FROM base_doctor WHERE id BETWEEN 201 AND 203
UNION ALL
SELECT '排班 4 条（含满号与最后一号）', '4', CAST(COUNT(*) AS CHAR), IF(COUNT(*) = 4, 'PASS', 'FAIL')
FROM base_schedule WHERE id BETWEEN 401 AND 404
UNION ALL
SELECT '角色码仅 PATIENT / DOCTOR', '2',
       CAST(COUNT(DISTINCT code) AS CHAR),
       IF(SUM(code NOT IN ('PATIENT', 'DOCTOR')) = 0 AND COUNT(DISTINCT code) = 2, 'PASS', 'FAIL')
FROM sys_role
UNION ALL
SELECT '号源不变量 0 <= remaining <= quota', '0 条违规',
       CAST(COUNT(*) AS CHAR),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM base_schedule
WHERE remaining_quota < 0 OR remaining_quota > quota
UNION ALL
SELECT '患者档案与账号一一对应（无孤儿）', '0 条违规',
       CAST(COUNT(*) AS CHAR),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM base_patient p
LEFT JOIN sys_user u ON u.id = p.user_id
WHERE u.id IS NULL
UNION ALL
SELECT '医生档案与账号一一对应（无孤儿）', '0 条违规',
       CAST(COUNT(*) AS CHAR),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM base_doctor d
LEFT JOIN sys_user u ON u.id = d.user_id
WHERE u.id IS NULL
UNION ALL
SELECT '排班的科室与医生所属科室一致', '0 条违规',
       CAST(COUNT(*) AS CHAR),
       IF(COUNT(*) = 0, 'PASS', 'FAIL')
FROM base_schedule s
JOIN base_doctor d ON d.id = s.doctor_id
WHERE d.department_id <> s.department_id
UNION ALL
SELECT '演示排班日期仍在未来', '4 条',
       CAST(COUNT(*) AS CHAR),
       IF(COUNT(*) = 4, 'PASS', 'FAIL')
FROM base_schedule
WHERE id BETWEEN 401 AND 404 AND visit_date >= CURDATE();
