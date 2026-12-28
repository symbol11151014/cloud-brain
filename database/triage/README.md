# 第一组 · AI 导诊

MySQL 8.4 LTS。按 [数据库设计](../../docs/database/05-数据库设计规范.md) 管理本组 SQL。

## 张潇予：导诊会话联调

在空测试库中按 001（会话）、002（消息）、003（摘要）顺序执行一次，应用不自动建表。
数据库会话使用上海时区。回滚仅限独立测试库：备份并确认无挂号等表引用后，逆序移除
triage_summary、triage_message、triage_session。共享库通过新版本脚本迁移。

- 师喏笛：使用 mysql 配置，登录验证后将 CurrentUserDTO 放入 Spring Security 的 principal，
  角色 PATIENT，patientId 取自可信身份。默认 dev 无数据库，不注册这四个接口。
- 马畅：带患者令牌 POST /api/v1/triage/sessions，保存返回的字符串 sessionId。
  在该路径下向 /{id}/messages 依次 POST {"content":"我咳嗽三天了"} 和 {"content":"鼻塞"}。
  GET 同一路径应按时间返回四条记录。GET /{id}/summary 在首轮后返回 422，第二轮后返回摘要。
  摘要生成后再发送返回 409，请新建会话。当前仅接入离线规则，非真实模型。
- 验收：刷新后使用原会话编号可恢复记录；另一患者读写该会话返回 403。
  在 backend 下运行 ./mvnw.cmd -Dtest=InterviewIntegrationTest test 可用 H2 和测试身份独立验证，
  不覆盖真实登录过滤器和 MySQL 环境的联调。

## 刘佳昕：挂号与就诊

空测试库在公共基础表之后，依次执行 001–005。004 创建挂号、就诊、挂号幂等和接诊操作幂等表；005 将两张幂等表的 `request_key` 迁移为 `ascii_bin`，已执行过 004 的已有库只需补执行 005。幂等键区分大小写、不做自动归一化，仅允许 ASCII 字母、数字、下划线和连字符，长度 1–128；不需要取消挂号或恢复号源。
挂号服务调用基础模块维护的 `ScheduleQuotaService.reserve(scheduleId)` 预留一个号源，并在同一事务中写入 BOOKED 挂号和 WAITING 就诊。挂号时保存姓名和病历号快照，并在排班内分配稳定号序，供 WAITING 队列展示；候诊查询不读取完整患者档案。挂号事务后续失败时由事务回滚恢复号源；当前不实现取消挂号，因此本流程不调用 `release`。
直接挂号省略 `sessionId`；导诊挂号必须传当前患者本人且已生成摘要的会话。

回滚仅限独立测试库：确认没有其他模块数据引用后，依次移除 `triage_registration_request`、
`triage_encounter_request`、`base_encounter`、`triage_registration`。共享测试库使用新版本迁移，不手工删表。
