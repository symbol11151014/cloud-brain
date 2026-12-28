import { test } from 'node:test'
import assert from 'node:assert/strict'
import { displayRisk, reviewPaths } from '../src/modules/prescription/views/evidenceDisplay.ts'
import { layout } from '../src/modules/prescription/views/riskLayout.ts'

const drug='布洛芬·样品'
const path={risk:'BLOCK',nodes:[drug,'布洛芬','过敏史'],reason:'命中过敏成分',source:'本地药库'}
const trace={risk:'BLOCK',paths:[path]}
const blocked={decision:'BLOCK',findings:[{drugs:[drug],reason:path.reason}],modelReview:null}

test('未收到模型结果时保留本地过敏拦截，不能生成 AI 审核边',()=>{
  for(const review of [undefined,blocked]){
    assert.equal(displayRisk(trace,review),'BLOCK')
    assert.deepEqual(reviewPaths(trace,review,[drug]),[path])
  }
  assert.equal(displayRisk(undefined,blocked),'BLOCK')
  assert.equal(displayRisk(undefined,undefined),undefined)
})

test('本地拦截与模型结果分开，模型通过不能覆盖本地拦截',()=>{
  const pass={decision:'PASS',findings:[]}
  assert.equal(displayRisk(trace,pass),'BLOCK')
  assert.equal(displayRisk(trace,{...blocked,modelReview:pass}),'BLOCK')
  assert.deepEqual(reviewPaths(trace,{...blocked,modelReview:pass},[drug]),[path])
  const paths=reviewPaths(trace,{...blocked,modelReview:{decision:'BLOCK',findings:blocked.findings}},[drug])
  assert.deepEqual(paths.map(p=>p.source),['本地药库','AI 复核'])
  assert.deepEqual(paths[1].nodes,[drug,'AI审核',path.reason])
})

test('禁忌关联和同成分过敏具有不同的关系标签',()=>{
  const product='左西替利嗪·样品'
  for(const [source,prior,expected] of [['DailyMed 4.1','西替利嗪','禁忌关联'],['本地药库','另一种药品','含有']]){
    const evidence={...path,source,nodes:[product,'左西替利嗪',prior,'过敏史']}
    const {edges}=layout([evidence],'患者','诊断',[product])
    assert.equal(edges.find(e=>e.a.text===prior && e.b.text==='左西替利嗪')?.label,expected)
    assert.equal(edges.find(e=>e.a.text===product)?.label,'含有')
  }
})
