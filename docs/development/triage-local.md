# AI 导诊本地联调：张潇予交接马畅

只使用虚构数据。这个入口位于测试目录，不是正式登录服务。使用 H2 内存库和离线追问规则，
不需要 MySQL、JWT 或模型密钥。浏览器刷新后可按原 sessionId 恢复，后端重启则全部清空。

## 启动

使用 JDK 17，确保 8080 端口空闲。在项目根目录打开 PowerShell：
```powershell
cd backend
.\mvnw.cmd spring-boot:test-run "-Dspring-boot.run.main-class=com.neuedu.cloudhospital.modules.triage.LocalInterview"
```
也可以从 IDE 运行测试目录 LocalInterview.main，工作目录必须为 backend。
看到 Started LocalInterview 后访问 http://127.0.0.1:8080/api/v1/triage/sessions（POST）。
Ctrl+C 停止。不要对外转发端口。仅启动默认 dev 后端不会提供这些测试身份。

第二个终端在 frontend 执行 pnpm install --frozen-lockfile 和 pnpm dev。
前端通过 Vite 的 /api 代理访问，不要在浏览器跨域直连后端。
如果代理尝试连接 ::1 导致 ECONNREFUSED，可用 node --dns-result-order=ipv4first node_modules/vite/bin/vite.js 启动前端。

## 接口验收

仅在本地给导诊请求添加 Authorization: Bearer demo-101，不要改公共拦截器或提交测试身份到生产代码。
在前端项目目录的第三个 PowerShell 终端也可以直接验证：
```powershell
$root = 'http://127.0.0.1:8080/api/v1/triage/sessions'
$h = @{Authorization='Bearer demo-101'}
$id = (Invoke-RestMethod -Method Post -Uri $root -Headers $h).data.sessionId
foreach ($text in @('我咳嗽三天了','鼻塞')) {
    $body = [Text.Encoding]::UTF8.GetBytes((@{content=$text} | ConvertTo-Json))
    (Invoke-RestMethod -Method Post -Uri "$root/$id/messages" -Headers $h -ContentType 'application/json;charset=utf-8' -Body $body).data
}
(Invoke-RestMethod -Uri "$root/$id/messages?pageNum=1&pageSize=20" -Headers $h).data.records
(Invoke-RestMethod -Uri "$root/$id/summary" -Headers $h).data
```

前端使用 src/api/http.ts 的 http 实例，已含 /api/v1，创建会话传 /triage/sessions 即可。
从 response.data.data 读取结果，ID 保持字符串。发送只传 content，响应为单条助手消息，不是流。
本例历史应为四条，摘要 duration 为三天，symptoms 包含咳嗽和鼻塞。

- 首轮后查询摘要返回 422，继续展示助手追问；完成后再次发送返回 409，提示新建会话。
- 无身份返回 401，换 Bearer demo-102 访问原会话返回 403。重启后旧会话可能不存在，请新建。
- 仅提供创建、发消息、查历史和查摘要。科室推荐、挂号和真实登录需另行联调。
- 在 backend 运行 .\mvnw.cmd "-Dtest=LocalInterviewTest" test 可自动使用随机本机端口复测。
