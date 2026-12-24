# 第一组 · 公共基础（common）

MySQL 8.4 LTS，库名 `cloud_hospital`，InnoDB / utf8mb4 / `utf8mb4_0900_ai_ci`。
表结构与字段说明见 [数据库设计规范](../../docs/database/05-数据库设计规范.md)，字典见 [数据字典](../../docs/database/06-数据字典-公共基础.md)。

## 执行顺序

按文件名三位序号顺序执行，只对新库执行一次。已合并的脚本不可改写，新增脚本递增编号。

| 顺序 | 脚本 | 内容 | 对应契约 |
|---|---|---|---|
| 1 | `001_create_sys_user.sql` | 登录账号 | `POST /auth/login`、`GET /auth/me` |
| 2 | `002_create_sys_role.sql` | 角色字典 PATIENT / DOCTOR | 同上 |
| 3 | `003_create_sys_user_role.sql` | 账号角色关系 | 同上 |
| 4 | `004_create_base_department.sql` | 科室 | `GET /departments` |
| 5 | `005_create_base_patient.sql` | 患者档案 | `GET /patients/{id}` |
| 6 | `006_create_base_doctor.sql` | 医生 | `GET /doctors`、`GET /doctors/{id}` |
| 7 | `007_create_base_schedule.sql` | 排班与号源 | `GET /schedules` |
| 8 | `008_seed_base_demo.sql` | 虚构演示数据（**可重复执行**） | 三组联调 |
| 9 | `900_verify_common.sql` | 只读自检，12 项全 PASS 才算初始化完成 | 验收 |

编号约定：`001–008` 为建表与种子，`900` 起为只读工具脚本；`rollback/` 不参与顺序执行。
后续新增脚本从 `009` 起递增（与组长约定一致），`triage` 的 001–003、004+ 归其他组，不在本目录。

示例：

```bash
mysql -h 127.0.0.1 -u root -p -e "CREATE DATABASE IF NOT EXISTS cloud_hospital DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql -h 127.0.0.1 -u root -p cloud_hospital < database/common/001_create_sys_user.sql
# ... 依次执行到 008
mysql -h 127.0.0.1 -u root -p --table cloud_hospital < database/common/900_verify_common.sql
```

### 重复执行与复位

- `008` 用 `INSERT ... ON DUPLICATE KEY UPDATE`（MySQL 8.0.19+）写成幂等脚本：编号固定，
  重跑不会因主键冲突失败，也不会打断其它组引用 `101 / 201 / 401` 等编号的外键。
- 重跑会把演示排班日期刷成“相对今天 +1 / +2 天”，并把剩余号源复位成
  6 / 0（满号）/ 1（最后一号）/ 8。**联调中已验证过号源扣减的库，重跑会清掉这些痕迹**，
  要保留验证结果时不要重跑。
- 建表脚本刻意保持严格 DDL（不加 `IF NOT EXISTS`）：结构漂移要立刻报错，而不是被静默跳过。

## 演示数据

| 账号 | 口令 | 角色 | 关联编号 |
|---|---|---|---|
| `demo_patient` | `demo-only` | PATIENT | patientId 101（演示患者，MR0001） |
| `sample_patient` | `demo-only` | PATIENT | patientId 102（样例患者，MR0002） |
| `other_patient` | `demo-only` | PATIENT | patientId 103（越权测试患者，MR0003） |
| `demo_doctor` | `demo-only` | DOCTOR | doctorId 201（全科门诊 301） |
| `sample_doctor` | `demo-only` | DOCTOR | doctorId 202（全科门诊 301） |
| `cardio_doctor` | `demo-only` | DOCTOR | doctorId 203（心血管内科 302） |

排班：401（201 / 301 / 明天上午 / 余 6）、402（201 / 301 / 明天下午 / 余 0，满号）、
403（202 / 301 / 后天上午 / 余 1，最后一号）、404（203 / 302 / 后天上午 / 余 8）。
日期用 `CURDATE()` 相对计算，任何一天执行都落在未来。

## 回滚

```bash
mysql -h 127.0.0.1 -u root -p cloud_hospital < database/common/rollback/999_drop_common_demo.sql
```

`rollback/` 目录不参与顺序执行，只在本机开发库或独立测试库使用；禁止在生产库执行，
也不要在共享联调库上无条件删表。若只想清空演示数据、保留结构，改为按
`base_schedule → base_doctor → base_patient → base_department → sys_user_role → sys_user → sys_role`
的顺序 `DELETE`，并显式带 `WHERE id IN (...)`。

## 不能在本目录做的事

- 不建 `triage_*`、`base_encounter`、`rx_*`、`emr_*` 表：分别由本组导诊/挂号就诊负责人与二、三组维护。
- 不在脚本里写入真实患者信息、真实手机号、生产口令。
- 不修改已合并脚本；字段变更走新增 `00x_alter_*.sql` 并与三组负责人评审。

## 初始化失败排查

| 报错 | 位置 | 含义与处理 |
|---|---|---|
| `ERROR 1049 Unknown database` | 任意脚本 | 没先建库，先执行上面的 `CREATE DATABASE` |
| `ERROR 1452 Cannot add or update a child row` | `005/006/007/008` | 被引用的父表数据缺失，通常是跳过了 `001–004` 或顺序反了 |
| `ERROR 1062 Duplicate entry` | 早期版本的 `008` | 已改为幂等脚本；若仍报错说明执行的是旧文件，确认文件已更新 |
| `ERROR 3819 Check constraint ... is violated` | `007` 或号源更新 | `remaining_quota` 越出 `0..quota`，说明有人绕过 `ScheduleQuotaService` 直接改表 |
| `ERROR 1064` 出现在 `008` 的 `AS new` | `008` | MySQL 低于 8.0.19，不支持行别名写法，需升级或改用 `VALUES(col)` 旧写法 |
