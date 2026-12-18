# Apifox 导入与协作

1. 打开团队测试项目，进入项目设置中的导入数据，选 OpenAPI/Swagger，上传 [cloud-hospital.openapi.json](cloud-hospital.openapi.json)。参考 [Apifox 官方说明](https://docs.apifox.com/import-openapi-swagger)。
2. 在预览中按标签核对公共基础 11、AI 导诊 9、处方助手 11、病历助手 11。共 38 个路径、42 个操作，部分路径同时有 GET 和 PUT。确认模型引用与示例能展开再导入。更新已有项目时先检查覆盖范围，保留团队环境和个人测试数据。
3. 本地服务地址配置为 `http://localhost:8080/api/v1`，登录完整地址应为 `http://localhost:8080/api/v1/auth/login`。前缀只出现一次。除登录外使用 Bearer 认证，令牌存个人环境变量，禁止导出到仓库。
4. 骨架阶段使用 Apifox 的 Mock 环境，选择成功或异常响应示例。示例中的 mock-token 无真实登录能力，Mock 不维护事务、状态或数据库。需要模拟下一个状态时另建测试示例，不改公共契约。
5. 联调时按当前用户分别保存 patientToken、doctorToken，并串联 sessionId、scheduleId、registrationId、encounterId、diagnosisId、prescriptionId、workflowId、noteId、recordId。所有 ID 原样作为字符串传递。审核时使用最新 version。带 Idempotency-Key 的请求每个新操作生成唯一键，网络重试复用原键。
6. 如发现字段不一致，按 operationId 提出契约变更，先合入仓库再更新共享项目。不得上传真实患者或密钥。
