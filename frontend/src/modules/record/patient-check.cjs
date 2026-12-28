// 用已构建的 Vue 页面和虚构响应验证患者跳转，不需要登录或连接数据库。
// 在仓库根目录执行 node frontend/src/modules/record/patient-check.cjs frontend/dist
const { chromium } = require('playwright')
const assert = require('node:assert/strict')
const path = require('node:path')
const dist = path.resolve(process.argv[2] || 'frontend/dist')
const large = '9007199254740993'
const rows = ['601', large, '603', '604', '605'].map((encounterId, i) => ({
  encounterId, patientId: i === 2 ? '102' : '101', recordId: String(91+i),
  status: i === 3 ? 'DRAFT' : 'ARCHIVED', version: 2
}))

async function run() {
  const browser = await chromium.launch({ channel: 'msedge' })
  try {
    const p = await browser.newPage({ viewport: { width: 390, height: 844 } })
    // 仅在隔离的浏览器上下文模拟已登录状态。下方拦截全部请求，不向真实服务发送令牌。
    await p.addInitScript(() => localStorage.setItem('cloud-hospital-access-token', 'record-test'))
    p.setDefaultTimeout(4000)
    const details = []
    let slow = false
    await p.route('**/*', async route => {
      const url = new URL(route.request().url())
      const name = url.pathname
      const reply = data => route.fulfill({ json: { code: 0, data } })
      if (name === '/record') return route.fulfill({ path: path.join(dist,'index.html') })
      if (name === '/record-demo/mode') return route.fulfill({ json: {mode:'mock'} })
      if (name.startsWith('/assets/')) return route.fulfill({ path: path.join(dist,name) })
      if (name === '/api/v1/auth/me') return reply({ role: 'PATIENT', patientId: '101' })
      if (name === '/api/v1/records') {
        const page = Number(url.searchParams.get('pageNum'))
        return reply({ total: rows.length, records: page === 1 ? rows.slice(0,1) : rows.slice(1) })
      }
      const id = name.split('/').at(-1)
      const row = rows.find(r => r.recordId === id)
      if (!row) return route.abort()
      details.push(id)
      if (slow && id === '91') await new Promise(resolve => setTimeout(resolve, 400))
      return reply({ summary: id === '95' ? {...row, patientId:'102'} : row,
        clinicalInfo: {chiefComplaint:'虚构内容'+id}, diagnoses:[], prescriptions:[], assessment:'示例' })
    })
    const open = query => p.goto('http://localhost/record'+query)
    const seen = text => p.getByText(text).first().waitFor()
    const select = id => p.locator('.row').filter({hasText:'就诊 '+id}).click()
    await open('?encounterId='+large)
    await seen('虚构内容92')
    if (process.env.T43_SHOTS) await p.screenshot({path:process.env.T43_SHOTS+'/patient.png'})
    assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth <= innerWidth), true)
    assert.equal(await p.locator('.row').count(),3)
    assert.deepEqual(details,['92'])
    await select('601')
    await seen('虚构内容91')
    await p.getByText('关闭预览').click()
    await seen('我的病历')
    assert.equal(new URL(p.url()).searchParams.has('encounterId'),false)
    slow = true
    const pending = p.waitForRequest('**/records/91')
    await select('601')
    await pending
    await select(large)
    await seen('虚构内容92')
    await p.waitForTimeout(550)
    assert.equal(await p.getByText('虚构内容92').count(),1)
    await select('605')
    await seen('病历信息不匹配')
    assert.equal(await p.getByText('虚构内容95').count(),0)
    const count = details.length
    for (const id of ['603','604','999','bad']) {
      await open('?encounterId='+id)
      await seen(id==='bad' ? '就诊编号无效' : '暂无可查看')
    }
    await open('')
    await seen('我的病历')
    await seen('就诊 601')
    assert.equal(details.length,count)
    console.log('通过：跨页定位、长编号、历史切换、关闭预览、迟到请求、归属异常、未归档、无效编号、无参数列表')
  } finally { await browser.close() }
}
run().catch(e => {console.error(e); process.exitCode=1})
