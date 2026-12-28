# 测试证据说明

- `boundary-test-results.json`：挂号契约、幂等键不同请求体、他人导诊会话测试，由 Python 脚本实际请求后生成。
- `review-replay-results.json`：接诊后原幂等键重放、大写键变体重放的实际响应。
- `rx-error-mapping-results.json`：处方诊断写接口跨模块异常核查的实际响应。
- `completion-test-2-result.json`：完成就诊、重放和历史查询脚本生成的结果。
- `concurrency-403-terminal-transcript.txt`：并发测试终端输出的人工转录，文件中已明确标注不是原始 stdout 自动保存。
- `rollback-401-terminal-transcript.txt`：初次 401 回滚测试终端输出及数据库前后对比的人工转录。
- `reg06-backend-20261228-194539.log.txt`：最终 410 复测的原始后端日志，含 traceId `5b9d97b428074eca` 和 `forced registration failure for rollback test` 堆栈。
- `reg06-result-20261228-194539.txt`：最终 410 复测的原始结果输出，含统一响应、余号和记录数。
- `reg06-final-summary.txt`：REG-06 最终证据整理摘要。
- `full-backend-test-summary.txt`：Maven 全量测试输出摘要。
- `screenshots/`：本机浏览器真实操作截图。

所有材料均已检查，不包含访问 Token、数据库密码、JWT 密钥或 GitHub 验证码。演示账号口令只存在于测试脚本或项目公开文档中，本目录证据不记录任何口令。
