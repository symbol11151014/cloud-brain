# 挂号并发死锁排查与修复验证

日期：2026-12-29
环境：一次性 Docker MySQL 8.4 容器 + 实际 Spring Boot 后端，独立 `cloud_hospital` 测试库；未使用现有联调库。
测试患者：101（`demo_patient`）、102（`sample_patient`）。
请求方式：Python 两线程通过 Barrier 同时发起 HTTP 挂号请求，每轮使用新的幂等键；轮次间仅清理本测试容器的挂号/就诊数据并恢复排班余号。

## 1. 修复前复现

- 排班 410（呼吸内科）与 414（消化内科），不同患者、不同排班、不同幂等键。
- 第 1 轮：一个请求 200，另一个 HTTP 500/10000；后端为 `CannotAcquireLockException: Deadlock found when trying to get lock`，位置为 `RegistrationStore.insertRegistration`。
- 第 2 轮再次出现一个 500，说明不是偶发单次请求。
- 代表 traceId：`36a77ba489774a0b`、`ea81615772f148ff`。

InnoDB 状态显示：

- 两个事务均在 `uk_triage_registration_schedule_queue` 上持有 supremum/gap lock；
- 随后双方都申请 `insert intention waiting`；
- 循环等待后 InnoDB 回滚其中一个事务。

原始结果：`deadlock-before-round-results.json`。
锁信息摘录：`deadlock-before-innodb-status.txt`。

## 2. 修复方式

`RegistrationService.create` 使用 `@Transactional(isolation = Isolation.READ_COMMITTED)`。

原因：

- `nextQueueNumber()` 的 `SELECT ... ORDER BY queue_number DESC LIMIT 1 FOR UPDATE` 在 RR 下可能持有跨排班间隙锁；
- READ COMMITTED 避免这类 supremum/gap lock；
- 同一排班仍先调用 `ScheduleQuotaService.reserve` 并持有 `base_schedule` 行锁至事务提交，因此同排班排队序号仍由该互斥关系串行分配；
- 不改变接口路径、请求/响应结构、状态枚举或数据库结构。

## 3. 修复后真实并发结果

### 跨排班

- 410 与 414 并发，连续 3 轮。
- 每轮两个请求均 HTTP 200/code=0，无死锁、无 500。
- 结果文件：`deadlock-after-cross-schedule-round-results.json`。

### 同一排班

- 两名患者同时预约 410，连续 3 轮。
- 每轮两个请求均 HTTP 200/code=0，无死锁、无 500。
- 每轮数据库排队序号均为 1、2，未出现重复、断号或唯一键冲突。
- 结果文件：`deadlock-after-same-schedule-round-results.json`。

## 4. 全量回归

修复后执行 `mvn -q test`：

- Tests run：195（含跳过项）
- 通过：159
- Skipped：36
- Failures：0
- Errors：0
- Maven 退出码：0

跳过项仍为此前已分类的 `RX_IT`、`T43_*` 和 `triage.benchmark` 环境开关，不计为真实联合流程通过。

## 5. 结论与边界

在本次 MySQL 8.4 独立环境和两轮/三轮并发模型下，原死锁已消失，且未观察到重复挂号、超卖或重复排队序号。后续仍需在三组联合环境使用马畅的 Node.js 脚本和真实 AI 导诊会话复跑，确认不同驱动、会话关联和数据量下结果一致；若联合库仍出现其他唯一索引死锁，应保留 `SHOW ENGINE INNODB STATUS` 再单独分析。
