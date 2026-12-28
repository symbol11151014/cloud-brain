// 固定使用本机离线演示服务。仅统计 HTTP 往返耗时，不记录响应正文。
const assert=require('node:assert/strict')
const fs=require('node:fs')
const host='http://127.0.0.1:18043'
async function test(){
 const mode=await (await fetch(host+'/record-demo/mode')).json()
 assert.equal(mode.mode,'mock')
 const id=String(Date.now()),rows=[]
 const routes={
   '暂存状态':'/records/encounters/'+id+'/working-copy',
   '审计查询':'/records/encounters/'+id+'/audit-events',
   '病历列表':'/records?patientId=101&status=ARCHIVED&pageNum=1&pageSize=10'
 }
 for(const [name,uri] of Object.entries(routes)){
   async function sample(){
     const start=performance.now()
     const response=await fetch(host+'/api/v1'+uri,{signal:AbortSignal.timeout(10000)})
     const ok=response.ok&&(await response.json()).code===0
     return {ok,ms:+(performance.now()-start).toFixed(2)}
   }
   for(let i=0;i<5;i++)assert.ok((await sample()).ok)
   for(const concurrency of [1,5,10]){
     const start=performance.now()
     const pool=await Promise.all(Array.from({length:concurrency},async()=>{
       const samples=[]
       for(let i=0;i<100/concurrency;i++)samples.push(await sample())
       return samples
     }))
     const elapsed=performance.now()-start
     const samples=pool.flat().sort((a,b)=>a.ms-b.ms)
     const row={name,concurrency,total:samples.length,ok:samples.filter(s=>s.ok).length,
       p50:samples[49].ms,p95:samples[94].ms,max:samples.at(-1).ms,rps:+(100000/elapsed).toFixed(1)}
     console.log(row.name,row.concurrency,row.ok,row.p95)
     rows.push({...row,samples})
   }
 }
 if(process.argv[2])fs.writeFileSync(process.argv[2],JSON.stringify({time:new Date().toISOString(),rows},null,2))
 assert.ok(rows.every(r=>r.ok===r.total))
}
test().catch(e=>{console.error(e);process.exitCode=1})
