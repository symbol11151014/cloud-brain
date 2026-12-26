import assert from 'node:assert/strict'

const root = 'http://127.0.0.1:18084/api/v1'
const path = '/triage/sessions'
async function api(route, token, body, expected = 200) {
  const res = await fetch(root + route, {
    method: body ? 'POST' : 'GET',
    headers: { 'Content-Type': 'application/json', ...(token && { Authorization: 'Bearer ' + token }) },
    body: JSON.stringify(body), signal: AbortSignal.timeout(30000), redirect: 'error'
  })
  const payload = await res.json()
  assert.equal(res.status, expected, route + ' HTTP ' + res.status)
  assert.equal(payload.code, expected === 403 ? 20003 : 0)
  return payload.data
}

const users = await Promise.all(['demo_patient', 'sample_patient', 'other_patient'].map(async username => {
  const { accessToken } = await api('/auth/login', null, { username, password: 'demo-only' })
  const { patientId } = await api('/auth/me', accessToken)
  assert.ok(patientId)
  return { patientId, token: accessToken }
}))
assert.equal(new Set(users.map(u => u.patientId)).size, 3)

async function history(user) {
  const start = performance.now()
  const page = await api(path + '?pageNum=1&pageSize=20', user.token)
  assert.ok(Array.isArray(page.records))
  return performance.now() - start
}
await Promise.all(users.map(history))
const start = performance.now()
const samples = []
for (let round = 0; round < 40; round++) samples.push(...await Promise.all(users.map(history)))
const seconds = (performance.now() - start) / 1000
samples.sort((a,b) => a-b)
const percentile = p => samples[Math.ceil(samples.length * p) - 1].toFixed(2)
console.log('history', { n: samples.length, p50ms: percentile(.5), p95ms: percentile(.95),
  maxMs: percentile(1), requestsPerSecond: (samples.length / seconds).toFixed(2) })

// Explicit opt-in: creates one demo session per user and can consume API credits.
if (process.argv.includes('--live')) {
  const sessions = await Promise.all(users.map(async u => {
    const session = await api(path, u.token, {})
    assert.equal(session.patientId, u.patientId)
    return path + '/' + session.sessionId + '/messages'
  }))
  await Promise.all(users.map((u,i) => api(sessions[(i+1)%3], u.token, undefined, 403)))
  console.log('cross-patient reads denied: 3/3')
  const results = await Promise.allSettled(users.map(async (u,i) => {
    const t = performance.now()
    const answer = await api(sessions[i], u.token, { content: '医院有哪些科室？请列出科室列表' })
    const elapsed = performance.now() - t
    assert.ok(answer.content.startsWith('可查询科室：') && answer.content.includes('全科门诊'),
      'No validated tool reply')
    const page = await api(sessions[i], u.token)
    assert.equal(page.total, 2)
    return elapsed.toFixed(2)
  }))
  console.log('tool ms', results.map(r => r.status === 'fulfilled' ? r.value : r.reason.message))
  if (results.some(r => r.status === 'rejected')) process.exitCode = 1
}
