# 公共基础 · 验证脚本

三个脚本分别验证「结构 / 复位安全」「认证与权限」「时间与号源一致性」，全部为**只读或临时库**操作，不会改动 `cloud_hospital` 的业务数据（`009_reset_guard_test.ps1` 只在随机临时库里跑复位）。

| 脚本 | 覆盖 | 期望 | 依赖 |
|---|---|---|---|
| `009_reset_guard_test.ps1` | 复位引用保护、结构漂移 fail-closed、开关一次性、`462+` 不受影响 | 12 项全 PASS | 本机 `mysql` 客户端 |
| `auth_and_permission_test.ps1` | 口令错误/为空、无令牌、乱码、篡改签名、篡改载荷、过期、签发者不符、错密钥、缺 role；患者越权、医生越权、身份隔离 | 21 项全 PASS | 后端已启动 |
| `schedule_time_consistency_test.ps1` | 时区与时钟、排班 7 天窗口、余号越界、查询端与库逐条一致、过期隐藏、满号/剩一号场景存在 | 16 项全 PASS | 后端已启动 + 本机 `mysql` 客户端 |

## 运行

```powershell
# 1) 复位安全（随机临时库，跑完自动清理）
pwsh -File database/common/tests/009_reset_guard_test.ps1

# 2) 认证与权限（默认 18080）
pwsh -File database/common/tests/auth_and_permission_test.ps1 -Base http://127.0.0.1:18080

# 3) 时区与号源一致性（默认 33306 / cloud_hospital）
pwsh -File database/common/tests/schedule_time_consistency_test.ps1 -Base http://127.0.0.1:18080 -Port 33306
```

## 前置条件

- 数据库按 `001`–`009` 初始化完成，`900_verify_common.sql` 19 项 PASS；
- 后端以 `mysql` profile 启动（真实 MySQL，非 H2），端口与 `-Base` 一致；
- 第 2 项中"医生读取有接诊关系的患者"要求 `base_encounter` 存在 `patient_id=101`、`doctor_id=201` 且状态为 `IN_PROGRESS`（`演示环境.ps1 reset` 会自动插入该记录）；若只有 `WAITING`，该用例按设计返回 `403/20003`，属预期。
- 第 3 项按 `ScheduleTimeRule` 自行推算"已过期"集合，并用当前系统时间比对，故**运行时刻越接近截止时间（11:30 / 16:30 / 20:30），差异越容易暴露**，建议在这几个时间点各跑一次。

## 判读

- 脚本以 `通过 N 项，失败 M 项` 结尾，`M > 0` 时退出码为 1，可直接接入 CI 或提交前自检；
- 失败行的「备注」列会给出期望与实际值（如 `余号 库=7 接口=6`），照此定位是数据问题还是接口问题。
