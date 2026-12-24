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
| 8 | `008_seed_base_demo.sql` | 虚构演示数据 | 三组联调 |

示例：

```bash
mysql -h 127.0.0.1 -u root -p -e "CREATE DATABASE IF NOT EXISTS cloud_hospital DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql -h 127.0.0.1 -u root -p cloud_hospital < database/common/001_create_sys_user.sql
# ... 依次执行到 008
```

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
