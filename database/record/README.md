# 第三组 · 病历助手

目标环境为 MySQL 8.4 LTS、JDK 17、Node.js 24、pnpm 11。原有 6 张表、11 个 HTTP 操作和 2 个对外查询接口见[病历助手接口文档](../../docs/api/09-病历助手接口文档.md)及[数据库设计](../../docs/database/05-数据库设计规范.md)。三组扩展后共 12 张表。新增能力仅供三组页面使用，未改公共 DTO、路由或 OpenAPI。**归档前增加服务端复核校验**，旧客户端直接归档会收到 409。详见[工作台接口、操作手册与测试报告](./工作台交付说明.md)。

## 本地联合联调

各组用自己的 MySQL 8.4 LTS 和同一份虚构数据。无需购买服务器或共享数据库密码。整合时在一台电脑上启动一个 Vue 前端、一个 Spring Boot 后端和一个本地库。

### 1. 建表与数据

从仓库根目录运行 `mysql --default-character-set=utf8mb4 -u 本地账号 -p`。新库按 common → triage → prescription → record 导入。前三个模块由对应组准备，以下入口只负责 record。已有病历表的库请跳到升级说明。

```sql
CREATE DATABASE IF NOT EXISTS cloud_hospital CHARACTER SET utf8mb4;
USE cloud_hospital;
SET SESSION time_zone = '+08:00';
-- 在此之前完成一、二组的脚本。以下 SOURCE 命令在 mysql 客户端中逐行执行。
SOURCE database/record/local/init.sql
```

返回 `record_tables = 12` 后再导入样例。下面的编号只用于本组演示，正式联调时替换成一组测试清单中的两个虚构患者编号。不要使用账号编号，不能指向真实患者。该脚本只补缺失资料，重复执行不覆盖已有记录。

```sql
SET @record_known_id = 101, @record_unknown_id = 102;
SOURCE database/record/local/joint_profiles.sql
```

| 样例 | 健康资料预期 | 验收方法 |
| --- | --- | --- |
| 101 | 已核实无过敏，当前用药为演示用药甲 | 处方组读取健康资料，核对空数组及用药清单 |
| 102 | 过敏史、当前用药均未知 | 处方复核返回 UNKNOWN，不自动判定通过 |

两个编号应为不同的正整数。首次在空表导入应新增 2 行，再次执行应新增 0 行。若返回 0 行且没有两条查询结果，检查会话变量和数据库。不要再执行固定编号的 002。联调数据回滚时只处理本次新增且未被后续使用的演示资料。

### 2. 启动与联调入口

用一组统一提供的测试账号登录，JWT 由公共登录流程签发。三组页面沿用公共 HTTP 客户端，后端从 Spring Security 上下文取得 CurrentUserDTO。不要在页面、URL 或测试脚本里传入密钥、伪造角色或直接填写患者身份。认证参数按一组说明注入，不自行定义第二套登录。

```powershell
# 从仓库根目录运行。先配置一组约定的认证变量。
$env:SPRING_PROFILES_ACTIVE='mysql'
$env:DB_URL='jdbc:mysql://127.0.0.1:3306/cloud_hospital?serverTimezone=Asia/Shanghai&characterEncoding=UTF-8'
$env:DB_USERNAME=Read-Host '本地数据库账号'
$env:DB_PASSWORD=[Net.NetworkCredential]::new('',(Read-Host '本地数据库密码' -AsSecureString)).Password
$env:RECORD_AI_MODE='mock'
Set-Location backend
.\mvnw.cmd spring-boot:run
```

另一终端在 frontend 下运行 `pnpm dev`。公共医生工作台可跳转至 `/record?encounterId=实际就诊编号`。患者进入 `/record` 只查看本人归档病历。公共登录、菜单及跳转由一组统一配置。

### 3. 直接挂号验收

1. 一组提供虚构医生账号、患者账号、实际患者编号和排班。患者直接挂号，接诊医生开始接诊，取返回的就诊编号。601、602 只用于独立演示，联调时不假设数据库自增编号。
2. 二组确认诊断和处方，或保留无处方病例。三组按就诊编号载入。无导诊摘要返回 204 时医生手填，404 时核对就诊编号，鉴权或服务错误不能按无摘要处理。
3. 执行流程、生成原文、建立草稿。若存在未处理处方，归档应返回 409。确认处方或补充诊断后，必须重新保存病历并复核。无处方且无待处理草稿也可归档。
4. 归档后检查二组历史病历、患者本人查看和 PDF 下载。医生单独点击完成就诊，调用一组的 `POST /api/v1/encounters/{id}/complete`。失败后只重试完成操作，复用原请求键，成功后状态为 COMPLETED。

## 三组独立模型配置

默认 `RECORD_AI_MODE=mock`，无需外网或密钥。三组不复用公共 AI 密钥，也不注册全局 ChatModel。其他组可以独立使用自己的供应商。只在普通后端启动前设置下面的变量。独立演示和自动化测试固定离线。

```powershell
$env:RECORD_AI_MODE='deepseek'
$env:RECORD_AI_BASE_URL='https://api.deepseek.com'
$env:RECORD_AI_MODEL='deepseek-flash'
$env:RECORD_AI_API_KEY=[Net.NetworkCredential]::new('',(Read-Host '三组 DeepSeek 密钥' -AsSecureString)).Password
```

Spring AI 同时处理文本和归档工具调用。[DeepSeek 接入参数](https://api-docs.deepseek.com/zh-cn/)支持按需替换模型名。按照[工具选择约束](https://api-docs.deepseek.com/zh-cn/api/create-chat-completion)，DeepSeek 模式关闭思考，归档时要求指定工具调用。服务端核对工具名称、次数、病历编号和版本后才提交。调用失败返回 502，超时返回 504，不自动切换到模拟结果。

其他兼容服务可用 `RECORD_AI_MODE=openai`，同时配置本组地址、模型和密钥。地址不要包含 `/chat/completions`。仅使用脱敏虚构数据，密钥不写入前端、代码或 Git。切回离线时关闭该终端，或设置 `RECORD_AI_MODE=mock` 并重启后端。

## 已有库升级与新增功能

**升级前备份并暂停病历写入。** 只执行过 001 的库先执行 `SOURCE database/record/003_record_revision.sql`。已完成 003 的库再执行 `SOURCE database/record/004_workspace.sql`。两个脚本各执行一次，核对 12 张表后再启用新版后端。没有修订表时保存修改会失败。脚本保留原有初稿和归档快照，补录仍存在的最新修订草稿。升级前已被覆盖的中间版本无法恢复。

以下路径均以 `/api/v1/records` 开头，沿用登录身份与病历访问权限。

| 页面操作 | 请求 | 使用说明 |
| --- | --- | --- |
| 病历质检 | POST `/{id}/quality?version=1` | 接诊医生保存后传当前版本。检查缺项、过敏史表述、诊断及处方变化。在线模式补充语义检查。修改后清除旧结果，医生仍需手动审核。 |
| 生成历史摘要 | POST `/encounters/{encounterId}/history-digest` | 先归档 601，再载入 602。仅汇总同一患者、同一医生最近 5 份其他归档记录，按序号回查原文。离线模式按日期整理。 |
| 对比已保存版本 | GET `/{id}/revisions` | 接诊医生保存一次修改后，选择初稿、修订或归档版本，切换只看差异或全部字段。 |
| 下载 PDF 供打印 | GET `/{id}/pdf` | 接诊医生或患者本人打开归档记录后下载，用 PDF 阅读器打印。服务端需要中文字体。A4 图像型教学副本不支持文字复制。 |

质检和摘要仅供参考，不写回诊疗意见。在线模式使用虚构脱敏数据，模型错误按原有错误码返回。

## 独立演示

使用单独的空白库。所有数据必须是虚构的。演示入口位于测试目录，仅监听本机 18043，提供固定模拟医生和一、二组查询替身。病历数据由三组真实接口写入演示库，不需要模型密钥。默认运行半小时，按 Ctrl+C 可提前结束。

1. 从仓库根目录启动 MySQL 8.4 客户端，通过有建库权限的本地账号运行以下语句。先确认库名未被使用。脚本不重建已有表。

```sql
CREATE DATABASE t43_demo CHARACTER SET utf8mb4;
USE t43_demo;
SOURCE database/record/001_create_record.sql
SOURCE database/record/002_demo_profile.sql
SOURCE database/record/003_record_revision.sql
SOURCE database/record/004_workspace.sql
```

2. 使用可访问演示库的账号，在仓库根目录的 PowerShell 运行以下命令。连接端口按本机实际设置。测试会直接提供构建后的 Vue 页面，无需另开 Vite。

```powershell
Set-Location frontend
pnpm install --frozen-lockfile
pnpm check
pnpm typecheck
node src/modules/record/build-demo.mjs
Set-Location ../backend
$env:DB_URL='jdbc:mysql://127.0.0.1:3306/t43_demo?serverTimezone=Asia/Shanghai'
$env:DB_USERNAME=Read-Host '演示库账号'
$env:DB_PASSWORD=[Net.NetworkCredential]::new('',(Read-Host '演示库密码' -AsSecureString)).Password
$env:T43_DEMO='true'
$env:JWT_SECRET=[guid]::NewGuid().ToString('N')+[guid]::NewGuid().ToString('N')
.\mvnw.cmd "-Dtest=RecordDemoTest" test
```

3. 看到 T4-3 demo ready 后，打开[演示首页](http://127.0.0.1:18043/record-demo)，点击「开始写病历」，自动准备虚构患者 101 和已确认的示例处方。仅支持本机 127.0.0.1。
4. 选择常规初诊、复诊随访，或只输入医生意图。执行成功后录入主诉与现病史，生成记录并采纳，逐项核对结构化字段。保存版本，执行分级质检，填写风险理由，勾选审核并确认归档。从左侧列表检查只读快照。模拟规则仅处理预设流程、复诊关键词及分节文本。

### 独立演示接入 DeepSeek

先按上文初始化本机 MySQL 8.4 的 `t43_demo` 并安装前端依赖。关闭占用 18043 的旧演示。在仓库根目录打开新的 PowerShell 窗口运行以下命令，按提示输入数据库密码和 [DeepSeek API Key](https://platform.deepseek.com/api_keys)。已有 `RECORD_AI_API_KEY` 时直接使用它。

```powershell
.\database\record\local\start-deepseek.ps1 -User root -Port 3306
```

默认使用 `deepseek-flash`。可加 `-Model deepseek-v4-pro`。看到 `mode=deepseek` 后打开 [演示页](http://127.0.0.1:18043/record-demo)。页面标签仅表示配置模式。填入虚构示例并生成记录，即可验证真实模型调用。相关内容会发送给 DeepSeek，可能产生费用。禁止使用真实患者信息。在线启动不会自动创建历史样例 600，若需要可先运行一次离线演示。模型故障不会静默降级。

停止后按上文普通演示命令重启即恢复离线。独立演示由 `T43_DEMO_AI` 单独控制，默认 mock。正式联调继续使用 `RECORD_AI_MODE`，不要启动演示测试服务。

### 现场展示建议

演示构建写入 `frontend/dist-record`，只供测试后端使用。联合部署仍用 `pnpm build` 生成的 `frontend/dist`。请勿混用或提交构建产物。依赖需提前安装。演示结束后关闭专用终端，避免继续使用测试环境变量。

1. 点击「开始写病历」，跟随绿色提示。找不到控件可点「定位这一步」。
2. 选择复诊随访、执行流程，点「填入虚构示例」。只在独立演示且临床表单为空时可填入。手动检查资料，再从底栏生成记录，右侧采纳后提取。核对每一项差异，确认无误再保存。
3. 分级质检后由医生复核，确认归档、下载 PDF，再完成就诊。想展示异常恢复时，质检前在右上角「模拟异常」中选择下次质检超时，或在完成就诊前模拟一次失败。重试完成就诊无需重新归档。
4. 再演示时点「返回首页」→「开始写病历」。原病历仍保留。

在装有 Playwright 和 Edge 的电脑上，可在仓库根目录运行 `node frontend/src/modules/record/presentation-check.cjs` 验证示例流程。测试使用本机演示服务，会新增虚构就诊数据。

详见[图解说明书](./病历助手使用说明.html)。

## 三组联合开发

- 正式联调库按 common、triage、prescription、record 顺序导入。新库依次执行 001、003、004，002 仅用于隔离演示或测试。使用 mysql profile，DB_URL 指向联合库，设置 DB_USERNAME、DB_PASSWORD。前端用 pnpm dev，入口为 /record?encounterId=实际就诊编号。默认 dev profile 无数据库，不会注册病历接口。
- 一组提供登录、患者权限、就诊、导诊摘要与写锁。前端沿用公共 Axios 客户端，后端从 Spring Security 已认证的 principal 读取 CurrentUserDTO。若一组采用其他身份封装，需要对接 RecordAccess.user。就诊写锁须在同一数据源事务内覆盖回调，并与二组写入互斥。查询无摘要允许补录，故障不当作空摘要。
- 二组提供确认诊断、确认处方和未完成处方检查。无处方返回空列表。草稿修改保持 RecordEdit 不变，服务端重取已确认诊断。归档检查版本及诊断、处方快照，发生变化返回 409 / 10009。请先保存并刷新，再重新核对。归档与快照写入同一事务。完成就诊由一组负责。
- 三组通过 RecordQueries 提供 HealthProfileQueryApi、MedicalRecordQueryApi。健康资料字段缺失表示未知，空数组表示已核实无。模块通过 Spring JDBC 参数化访问本组表。幂等键按用户和操作分别保存在流程、病历、归档表，未直接读写其他组的表。
- 公共 AI_MODE 仍由公共模块管理。病历模块只按本页的 RECORD_AI_* 变量选择模型，避免其他组切换模型时将病历数据发给错误的供应商。

## 自动化回归

在另一个空白库 t43_test 中依次导入 001、002、003、004。使用上面的账号输入方式，在 backend 目录执行以下命令。测试账号须有测试库读写权限，集成测试结束后回滚。默认未开启 T43_TEST 时数据库用例会跳过，演示与回归应分开运行。

```powershell
$env:T43_DEMO='false'
$env:T43_TEST='true'
$env:DB_URL='jdbc:mysql://127.0.0.1:3306/t43_test?serverTimezone=Asia/Shanghai'
.\mvnw.cmd test
```

RecordIntegrationTest 覆盖病历接口、版本冲突、越权、无处方、处方变化、幂等和重新审核。RecordAITest 在本机模拟模型协议并验证异常与工具调用，不发送外部请求。测试完成后关闭该终端以释放临时环境变量。

### 二、三组接口复测

使用包含处方模块的代码，在空白的 `t43_joint_test` 库执行。以下仅适用于隔离测试，不能拿业务库运行。使用 MySQL 8.4 客户端，从仓库根目录执行。

```sql
CREATE DATABASE t43_joint_test CHARACTER SET utf8mb4;
USE t43_joint_test;
SET SESSION time_zone = '+08:00';
SOURCE database/prescription/001_prescription.sql
SOURCE database/prescription/003_evidence.sql
SOURCE database/prescription/006_diagnosis_alias.sql
SOURCE database/prescription/007_calamine_training.sql
SOURCE backend/src/test/resources/prescription/002_demo.sql
SOURCE database/record/local/init.sql
SET @record_known_id = 101, @record_unknown_id = 102;
SOURCE database/record/local/joint_profiles.sql
```

在 backend 目录沿用测试库账号，端口按本机设置。

```powershell
$env:T43_JOINT='true'
$env:DB_URL='jdbc:mysql://127.0.0.1:3306/t43_joint_test?serverTimezone=Asia/Shanghai'
.\mvnw.cmd "-Dtest=RecordPrescriptionTest" test
```

预期执行 4 项且没有跳过。覆盖确认处方回读、处方草稿拦截、补充诊断后再次审核、未知过敏史。测试中两组均使用真实查询服务，登录、就诊写锁、幂等服务和外部模型使用测试替身。真实 JWT 登录和完成就诊需等一组实现接入后按上方流程验证。

## 回滚

MySQL 建表会隐式提交。导入前备份目标库并记录已有表。初始化失败时，先核对本次新增的表，再按 emr_workspace_receipt、emr_audit_event、emr_reference、emr_review、emr_working_copy、emr_record_revision、emr_archive、emr_record、emr_note、emr_step、emr_workflow、emr_health_profile 顺序撤销本次新建的空表。已有诊疗数据的库应恢复到备份并校验归档明细，禁止直接清空。演示脚本只插入 101、102 的健康资料，回滚时核对样例内容和来源，避免误删同编号的其他数据。
