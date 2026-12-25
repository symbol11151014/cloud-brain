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
| 8 | `008_seed_base_demo.sql` | 第一轮基础演示数据：2 科室 / 3 医生 / 4 条排班（**可重复执行**） | 三组联调 |
| 9 | `009_seed_base_more_demo.sql` | 第二轮扩充演示数据：再补 13 科室 / 27 医生 / 57 条排班（累计 15 科室 / 30 医生 / 61 排班 / 33 账号，**可重复执行**） | 三组联调 |
| 10 | `900_verify_common.sql` | 只读自检，19 项全 PASS 才算初始化完成 | 验收 |

编号约定：`001–009` 为建表与种子，`900` 起为只读工具脚本；`rollback/` 不参与顺序执行。
后续新增脚本从 `010` 起递增（与组长约定一致），`triage` 的 001–003、004+ 归其他组，不在本目录。

示例：

```bash
mysql -h 127.0.0.1 -u root -p -e "CREATE DATABASE IF NOT EXISTS cloud_hospital DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql -h 127.0.0.1 -u root -p cloud_hospital < database/common/001_create_sys_user.sql
# ... 依次执行到 009
mysql -h 127.0.0.1 -u root -p --table cloud_hospital < database/common/900_verify_common.sql
```

### 重复执行与复位（两个脚本语义不同，别混用）

- `008`（第一轮，复位式）：`INSERT ... ON DUPLICATE KEY UPDATE`，重跑会把 `401-404` 四条基础演示排班
  的日期刷回“今天 +1 / +2 天”、余号复位成预设形态。**这四条一旦被真实挂号引用，就不要重跑 `008`。**
- `009`（第二轮，安全式）：科室 / 医生 / 账号仍是 upsert，但只刷新文案字段（名称、职称、擅长、简介、口令摘要），
  不动编号与关联；**排班用 `INSERT IGNORE`，已存在的行一律不更新**。所以隔天重跑 `009`：
  - **不会**把已经扣减的号源复位（`remaining_quota` 保持现状）；
  - **不会**改动已被挂号引用的排班日期（`visit_date` 保持现状）；
  - 只补库里缺的行（比如别人只跑了 `008` 没跑 `009`）。
- 演示前想把演示段排班“重置到今天 → +7 天窗口、余号复位成预设形态”，必须**显式声明刷新**：

  ```bash
  mysql ... cloud_hospital -e "SET @demo_refresh := 1; SOURCE .../database/common/009_seed_base_more_demo.sql;"
  ```

  该模式只会 `DELETE` 掉本脚本独占的 `405-461` 这 57 条演示排班再重写（`462` 及以后归其它组与自增，永不触碰）。
  **执行前先停业务服务**（后端/前端不再发起挂号），复位属于停机维护动作；脚本能保证「已有挂号不被删」，保证不了并发时序。

  删除前脚本会先做**挂号引用保护检查**：`triage_registration.schedule_id` 并没有指向 `base_schedule` 的外键，
  所以靠外键报错兜不住。脚本自己统计 `405-461` 中被挂号记录引用的排班条数：

  - **有引用** → 拒绝整段复位，打印「已拒绝复位：405-461 中有 N 条排班已被挂号记录引用……」，一行都不删，
    其余 `INSERT IGNORE` 照常补缺；
  - **无引用** → 正常删除重写；
  - 只建 `common` 的空库里 `triage_registration` 还不存在 → 按「无引用」处理，允许初始化；
  - 表**已存在但缺 `schedule_id` 列** → 视为表结构漂移，**一律拒绝复位**（fail-closed），无法判断引用时不动数据。

  自测：`pwsh -File database/common/tests/009_reset_guard_test.ps1`（随机临时库，只清理本次自建的那个库，12 项断言，
  含「表缺列拒绝复位」「真实挂号引用 408 后执行复位被拒」与「清空挂号后复位恢复」）。

  另外复位开关是**一次性**的：脚本一进来就把 `@demo_refresh` 读进 `@demo_refresh_run` 并立即清零，
  中途任何语句失败都不会留下“下次再跑又删一遍”的残留标记。
- 排班日期都用 `CURDATE() + n`，`008` 与 `009` 各自只碰自己的编号段（`401-404` / `405-461`），互不撞唯一键。
- 建表脚本刻意保持严格 DDL（不加 `IF NOT EXISTS`）：结构漂移要立刻报错，而不是被静默跳过。

## 演示数据

规模：**15 个科室（301-315）、30 名医生（201-230）、61 条排班（401-461，覆盖今天到未来 7 天）、33 个演示账号**。
完整清单（含每名医生的科室、职称、擅长方向与全部排班）见
[数据库初始化与测试账号](../../docs/database/09-数据库初始化与测试账号.md)。

| 账号 | 口令 | 角色 | 关联编号 |
|---|---|---|---|
| `demo_patient` | `demo-only` | PATIENT | patientId 101（演示患者，MR0001） |
| `sample_patient` | `demo-only` | PATIENT | patientId 102（样例患者，MR0002） |
| `other_patient` | `demo-only` | PATIENT | patientId 103（越权测试患者，MR0003） |
| `demo_doctor` | `demo-only` | DOCTOR | doctorId 201（全科门诊 301，主治医师） |
| `sample_doctor` | `demo-only` | DOCTOR | doctorId 202（全科门诊 301，副主任医师） |
| `cardio_doctor` | `demo-only` | DOCTOR | doctorId 203（心血管内科 302，主治医师） |

其余 27 个医生账号按「科室英文名 + `_doctor` + 序号」命名，编号连续（`009` 新增）：

| 账号 | 医生 | 科室 | 账号 | 医生 | 科室 |
|---|---|---|---|---|---|
| `cardio_doctor2` | 204 李文涛 | 302 心血管内科 | `ortho_doctor2` | 216 吴倩 | 308 骨科 |
| `resp_doctor1` | 205 赵敏 | 303 呼吸内科 | `ped_doctor1` | 217 邓雪 | 309 儿科 |
| `resp_doctor2` | 206 周立新 | 303 呼吸内科 | `ped_doctor2` | 218 曹阳 | 309 儿科 |
| `gastro_doctor1` | 207 陈晓峰 | 304 消化内科 | `derm_doctor1` | 219 冯佳 | 310 皮肤科 |
| `gastro_doctor2` | 208 刘颖 | 304 消化内科 | `derm_doctor2` | 220 蒋楠 | 310 皮肤科 |
| `neuro_doctor1` | 209 孙浩 | 305 神经内科 | `ent_doctor1` | 221 韩雪松 | 311 耳鼻喉科 |
| `neuro_doctor2` | 210 何静 | 305 神经内科 | `ent_doctor2` | 222 秦岚 | 311 耳鼻喉科 |
| `endo_doctor1` | 211 郑凯 | 306 内分泌科 | `oph_doctor1` | 223 顾明 | 312 眼科 |
| `endo_doctor2` | 212 林芳 | 306 内分泌科 | `oph_doctor2` | 224 卢静 | 312 眼科 |
| `surg_doctor1` | 213 高鹏 | 307 普外科 | `dent_doctor1` | 225 沈立 | 313 口腔科 |
| `surg_doctor2` | 214 徐磊 | 307 普外科 | `dent_doctor2` | 226 白露 | 313 口腔科 |
| `ortho_doctor1` | 215 马超 | 308 骨科 | `tcm_doctor1` | 227 岳彤 | 314 中医科 |
| | | | `tcm_doctor2` | 228 温海 | 314 中医科 |
| | | | `rehab_doctor1` | 229 唐宁 | 315 康复医学科 |
| | | | `rehab_doctor2` | 230 费阳 | 315 康复医学科 |

排班编号与账号规则：医生 `20x` 对应账号 `13xx`（201→1301 … 230→1330），每个科室 2 名医生、每名医生
1 个上午班 + 1 个下午班，分布在今天到未来 7 天。三种号源形态固定保留：

| 形态 | 排班编号 |
|---|---|
| 满号（`remaining_quota = 0`） | 402（201 全科）、416（208 消化内科）、434（217 儿科）、452（226 口腔科） |
| 只剩最后一个号（`remaining_quota = 1`） | 403（202 全科，quota 3）、420（210 神经内科，quota 4）、439（219 皮肤科，quota 1）、457（228 中医科，quota 3） |
| 正常有余号 | 其余 53 条 |

`401-404` 为第一轮就在使用的固定编号，含义保持不变；其它组引用这些编号的外键不会断。
`009` 另外补了 3 条“今天”的对照班次 `405-407`（301 上午、301 下午、303 上午），用于演示「同一时段过了截止点就被隐藏」。

号源能不能约由后端 `ScheduleTimeRule` 统一判断，不是看数据本身：上午场 11:30、下午场 16:30、晚间场 20:30 截止；
过期排班不出现在 `GET /schedules` 结果里，`ScheduleQuotaService.reserve` 会抛 422/10022。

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
