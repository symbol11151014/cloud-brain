import { test } from 'node:test'
import assert from 'node:assert/strict'
import { createServer as server } from 'node:http'
import { once } from 'node:events'
import { createServer as vite } from 'vite'

test('处方和病历使用同一份导诊摘要契约', async t => {
  const app = await vite({ configFile: false, optimizeDeps: { noDiscovery: true, include: [] }, server: { middlewareMode: true, hmr: false }, appType: 'custom' })
  t.after(() => app.close())
  const { http } = await app.ssrLoadModule('/src/api/http.ts')
  const { rx } = await app.ssrLoadModule('/src/modules/prescription/api/rx.ts')
  const { records } = await app.ssrLoadModule('/src/modules/record/api/records.ts')
  let status, body
  const mock = server((req, res) => {
    if (req.url !== '/api/v1/triage/encounters/601/summary') return res.writeHead(400).end()
    res.writeHead(status, { 'Content-Type': 'application/json' })
    res.end(JSON.stringify(body))
  })
  mock.listen(0, '127.0.0.1')
  await once(mock, 'listening')
  t.after(() => mock.close())
  http.defaults.baseURL = 'http://127.0.0.1:' + mock.address().port + '/api/v1'
  http.defaults.proxy = false
  for (const [name, read] of [['处方', rx.summary], ['病历', records.triage]]) {
    await t.test(name, async () => {
      status = 200
      body = { code: 0, data: { encounterId: '601', chiefComplaint: '演示主诉', symptoms: [] } }
      assert.deepEqual(await read('601'), body.data)
      body.data.encounterId = '602'
      await assert.rejects(read('601'), /不匹配/)
      body.data = null
      await assert.rejects(read('601'), /响应异常/)
      status = 204
      body = undefined
      assert.equal(await read('601'), undefined)
      status = 404
      body = { code: 10004, message: '资源不存在' }
      await assert.rejects(read('601'), /就诊不存在/)
      for (status of [401, 403, 500]) {
        await assert.rejects(read('601'), err => err.response?.status === status)
      }
    })
  }
})
