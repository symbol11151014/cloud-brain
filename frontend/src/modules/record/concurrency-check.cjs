// 在独立演示进程运行。所有请求使用新建的虚构就诊编号。
const assert=require('node:assert/strict')
const {randomUUID}=require('node:crypto')
const root='http://127.0.0.1:18043/api/v1/records'
const v=String(Date.now())
const scoped='/encounters/'+v
async function request(path,method='GET',payload,key=randomUUID(),status=200){
  const response=await fetch(root+path,{method,headers:{'Content-Type':'application/json','Idempotency-Key':key},body:JSON.stringify(payload)})
  const body=await response.json()
  assert.equal(response.status,status,JSON.stringify([path,body.code,body.message]))
  return body.data
}
async function run(){
  const {source}=await request(scoped+'/working-copy')
  const content={clinicalInfo:{encounterId:v,chiefComplaint:'测试',presentIllness:'虚构'},assessment:'手写文书',references:[],accepted:[]}
  let revision=0
  const times=[]
  for(let i=0;i<30;i++){
    const now=performance.now()
    revision=await request(scoped+'/working-copy','PUT',{expectedRevision:revision,baseVersion:0,content})
    times.push(performance.now()-now)
  }
  const p95=times.sort((a,b)=>a-b)[28]
  console.log('30 次暂存 P95',p95.toFixed(1),'ms')
  assert.ok(p95<1000)
  const {record}=await request(scoped+'/commit','POST',{expectedRevision:revision,baseVersion:0,sourceDigest:source.digest})
  const id='/'+record.summary.recordId
  assert.equal(record.summary.version,1)
  const report=await request(id+'/inspection?version=1','POST')
  const reasons=Object.fromEntries(report.issues.map((_,i)=>[i,'模拟核实']))
  await request(id+'/reviews','POST',{batch:report.batch,version:1,reasons})
  const key=randomUUID()
  const calls=await Promise.all(Array.from({length:10},()=>request(id+'/archive','POST',{version:1,confirmed:true},key)))
  assert.ok(calls.every(x=>x.summary.status==='ARCHIVED' && x.summary.version===2))
  assert.equal((await request(scoped+'/audit-events?action='+encodeURIComponent('病历归档'))).length,1)
  console.log('10 次并发提交，1 次归档')
}
run().catch(e=>{console.error(e);process.exitCode=1})
