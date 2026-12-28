<script setup lang="ts">
import {computed,onMounted,reactive,ref,watch} from 'vue'
import {isAxiosError} from 'axios'
import type {ClinicalInfoDTO, DiagnosisDTO, EncounterDTO, HealthProfileDTO, PatientDTO,
  PrescriptionDTO, PrescriptionItemDTO, DrugDTO} from '../../../types/shared'
import {rx,type Check,type Match,type Suggestion,type ReviewOutcome} from '../api/rx'
import RecordHistory from './RecordHistory.vue'
import GraphPanel from './GraphPanel.vue'
import RetrievalGraph from './RetrievalGraph.vue'
import RiskGraph from './RiskGraph.vue'
import EvidencePanel from './EvidencePanel.vue'
import {normalizeQuantity,validQuantity,calculateQuantity,sumQuantities} from './quantity'
import '../workspace.css'
import DiagnosisEditor from './DiagnosisEditor.vue'

const {id}=defineProps<{id:string}>()
const visit=ref<EncounterDTO>(), patient=ref<PatientDTO>(), profile=ref<HealthProfileDTO>()
const info=reactive<ClinicalInfoDTO>({encounterId:id,chiefComplaint:'',presentIllness:''})
const dxList=ref<DiagnosisDTO[]>([]), dxId=ref(''), suggestions=ref<Suggestion[]>([])
const diagnosisEditor=ref<InstanceType<typeof DiagnosisEditor>>()
const orders=ref<PrescriptionDTO[]>([]), order=ref<PrescriptionDTO>()
const lines=ref<PrescriptionItemDTO[]>([]), check=ref<ReviewOutcome>(), candidates=ref<Match[]>([])
const excludedCandidates=ref<Match[]>([])
const dxKey=(d:Pick<DiagnosisDTO,'diagnosisCode'|'diagnosisName'>)=>
  JSON.stringify([d.diagnosisCode.trim().toUpperCase(),d.diagnosisName.trim()])
const uniqueDiagnoses=computed(()=>{
  const entries=new Map<string,DiagnosisDTO>()
  for(const d of dxList.value){
    if(!entries.has(dxKey(d)) || d.diagnosisId===dxId.value) entries.set(dxKey(d),d)
  }
  return [...entries.values()]
})
const specifications=reactive<Record<string,string>>({})
async function lookupSpecification(item:PrescriptionItemDTO){
  if(specifications[item.drugId])return
  try {
    const match=(await rx.drugs(item.drugName)).find(d=>d.drugId===item.drugId)
    if(match)specifications[item.drugId]=match.specification
  } catch { /* Catalog data is optional for viewing historical prescriptions. */ }
}
const expanded=ref<string>()
const manualTotals=new WeakSet<PrescriptionItemDTO>()
function updateUsage(row:PrescriptionItemDTO,field:string){
  check.value=undefined
  if(field==='quantity'){
    if(row.quantity)manualTotals.add(row)
    else manualTotals.delete(row)
    return
  }
  if(manualTotals.has(row)||!['片','粒'].includes(row.unit)||field==='route')return
  const dose=row.dosage.match(/^(\d+(?:\.\d{1,3})?)\s*(片|粒)$/)
  const freq=row.frequency.match(/^每[天日]\s*(\d+)\s*次$/)
  const days=row.duration.match(/^(\d+)\s*[天日]$/)
  if(dose&&dose[2]===row.unit&&row.frequency==='仅一次'){
    row.quantity=validQuantity(dose[1])?dose[1]:''
    return
  }
  if(!dose||dose[2]!==row.unit||!freq||!days){row.quantity='';return}
  row.quantity=calculateQuantity(dose[1],freq[1],days[1])??''
}
const totals=computed(()=>{
  const groups=new Map<string,string[]>()
  for(const {unit,quantity} of lines.value){
    if(!validQuantity(quantity))return '总量待填写'
    groups.set(unit,[...(groups.get(unit)??[]),quantity])
  }
  return [...groups].map(([unit,values])=>sumQuantities(values)+' '+unit).join(' · ')
})
const graph=ref<InstanceType<typeof RiskGraph>>()
const focusName=ref('')
const checking=ref(false), checkFailed=ref(false)
const graphRisk=ref<Check['risk']>()
const checkedRisk=computed(()=>check.value && (graphRisk.value==='BLOCK'?'BLOCK':check.value.decision))
const pendingLabel=computed(()=>{
  if(dirty.value)return '已修改，待复查'
  if(checking.value)return '正在检查…'
  if(checkFailed.value)return graphRisk.value==='BLOCK'?'存在冲突 · 复核未完成':'复核未完成，请重试'
  return graphRisk.value && graphRisk.value!=='PASS'?labels[graphRisk.value]:'待检查'
})
function locate(name:string){
  focusName.value=name
  document.getElementById('rx-item-'+lines.value.find(i=>i.drugName===name)?.drugId)?.scrollIntoView({block:'nearest'})
}
const keyword=ref(''), results=ref<DrugDTO[]>([]), error=ref(''), busy=ref(false)
const active=computed(()=>visit.value?.status==='IN_PROGRESS')
const editing=computed(()=>active.value && order.value?.status==='DRAFT')
function editable(items:PrescriptionItemDTO[]){
  return items.map(item=>{
    const row={...item}
    if(fields.some(f=>row[f]==='待医生核定'))row.quantity=''
    for(const f of fields)if(row[f]==='待医生核定')row[f]=''
    row.quantity=normalizeQuantity(row.quantity)
    return row
  })
}
const dirty=computed(()=>!!order.value&&JSON.stringify(lines.value)!==JSON.stringify(editable(order.value.items)))
const labels={BLOCK:'存在冲突',WARNING:'需要调整',UNKNOWN:'待核对',PASS:'检查通过'}
const fields=['route','dosage','frequency','duration','quantity'] as const
const names={dosage:'单次用量',frequency:'频次',route:'途径',duration:'疗程',quantity:'总量'}
const keys=new Map<string,string>()
function empty(message:string) { error.value=message }
async function once<T>(signature:unknown, send:(key:string)=>Promise<T>) {
  const name=JSON.stringify(signature)
  const key=keys.get(name)??Array.from(crypto.getRandomValues(new Uint8Array(16)),x=>x.toString(16).padStart(2,'0')).join('')
  keys.set(name,key)
  const value=await send(key)
  keys.delete(name)
  return value
}
async function run(action:()=>Promise<void>) {
  if(busy.value)return
  busy.value=true
  error.value=''
  try{await action()}catch(e){
    error.value=isAxiosError(e)?e.response?.data?.message||'无法连接就诊服务，请稍后重试':(e as Error).message
  }finally{busy.value=false}
}
function choose(o?:PrescriptionDTO){
  usage.value=undefined
  decision.value=null
  graphRisk.value=undefined
  checkFailed.value=false
  if(o && o.encounterId!==id) throw Error('处方与就诊不匹配')
  candidates.value=[]
  excludedCandidates.value=[]
  expanded.value=undefined
  focusName.value=""
  order.value=o
  lines.value=editable(o?.items??[])
  if(o?.status==='DRAFT')expanded.value=lines.value.find(row=>fields.some(f=>!row[f]))?.drugId
  check.value=undefined
  results.value=[]
  if(o){
    dxId.value=o.diagnosisId
    o.items.forEach(lookupSpecification)
  }
}
function replace(o:PrescriptionDTO){
  choose(o)
  orders.value=[o,...orders.value.filter(x=>x.prescriptionId!==o.prescriptionId)]
}
const summaryError=ref('')
async function prefill(){
  try{
    const s=await rx.summary(id)
    summaryError.value=''
    if(!s)return
    const symptoms=s.symptoms.map(x=>x.trim()).filter(Boolean).join('、')
    if(!info.chiefComplaint)info.chiefComplaint=s.chiefComplaint.trim()
    if(!info.presentIllness&&symptoms)info.presentIllness=[symptoms,s.duration?.trim()].filter(Boolean).join('，')
  }catch(e){
    summaryError.value=e instanceof Error ? e.message : '导诊摘要读取失败，请手动录入'
  }
}
function load(){
  return run(async()=>{
    if(!/^[1-9]\d{0,18}$/.test(id))throw Error('就诊编号无效')
    const v=await rx.encounter(id)
    if(v.encounterId!==id)throw Error('就诊信息不匹配')
    const [p,h,dx,all]=await Promise.all([rx.patient(v.patientId),rx.profile(v.patientId),rx.diagnoses(id),rx.prescriptions(id)])
    if(p.patientId!==v.patientId||h.patientId!==v.patientId||[...dx,...all].some(x=>x.encounterId!==id))
      throw Error('患者或就诊信息不匹配')
    patient.value=p;profile.value=h;dxList.value=dx;orders.value=all
    dxId.value=dx[0]?.diagnosisId??''
    choose(all.find(x=>x.status==='DRAFT')??all[0])
    if(v.status==='IN_PROGRESS')await prefill()
    visit.value=v
  })
}
onMounted(load)
function windowConfirm(){return window.confirm("放弃未保存的处方修改？")}
function selectDx(value:string) {
  if(dirty.value && order.value && !window.confirm('放弃未保存的处方修改？'))return
  dxId.value=value
  candidates.value=[]
  choose(orders.value.find(x=>x.diagnosisId===value && x.status==='DRAFT'))
}
function suggest(){
  run(async()=>{
    suggestions.value=await rx.suggest(info)
    if(!suggestions.value.length)empty('暂无建议')
  })
}
function approve(entries:{diagnosisName:string;diagnosisCode:string}[]){
  if(entries.some(x=>!x.diagnosisCode||!x.diagnosisName)){error.value='请补全编码和名称';return}
  const fresh=entries.filter((x,i)=>!dxList.value.some(d=>dxKey(d)===dxKey(x))&&entries.findIndex(y=>dxKey(y)===dxKey(x))===i)
  if(!fresh.length){
    if(entries.length && entries.every(x=>dxList.value.some(d=>dxKey(d)===dxKey(x)))){
      diagnosisEditor.value?.reset()
    }else error.value='没有新增诊断'
    return
  }
  if(!window.confirm('确认以下诊断？\n'+fresh.map(x=>x.diagnosisName+' '+x.diagnosisCode).join('\n')))return
  run(async()=>{
    const added=[]
    for(const entry of fresh){
      const body={...entry,encounterId:id,confirmed:true as const}
      const dx=await once(body,key=>rx.confirmDiagnosis(body,key))
      dxList.value.unshift(dx)
      added.push(dx)
    }
    selectDx(added[0].diagnosisId)
    diagnosisEditor.value?.reset()
  })
}
const selectedDrugs=ref<string[]>([])
watch(candidates,()=>selectedDrugs.value=[],{flush:'sync'})
function includeDrug(d:DrugDTO){
  if(editing.value){add(d);return}
  if(!candidates.value.some(c=>c.drug.drugId===d.drugId))candidates.value.push({drug:d,reason:'医生添加'})
  if(!selectedDrugs.value.includes(d.drugId))selectedDrugs.value.push(d.drugId)
  results.value=[];keyword.value=''
}
function rejectDrug(id:string){
  candidates.value.splice(candidates.value.findIndex(c=>c.drug.drugId===id),1)
  selectedDrugs.value=selectedDrugs.value.filter(x=>x!==id)
}
async function manualDraft(){
  const body={...plan(),drugIds:[...selectedDrugs.value]}
  const o=await once(['manual',body],k=>rx.manual(body,k))
  replace(o)
  expanded.value=o.items[0]?.drugId
}
const phase=ref('')
const usage=ref<import('../api/rx').Usage>()
function suggestionsFor(row:PrescriptionItemDTO,field:string){
  const reference=usage.value&&row.drugId===order.value?.items[0]?.drugId?usage.value:undefined
  const common:Record<string,string[]>={
    dosage:['片','粒'].includes(row.unit)?['0.5','1','2'].map(n=>n+' '+row.unit):[],
    frequency:['每日 1 次','每日 2 次','每日 3 次','仅一次','按需'],
    route:['口服','外用','滴眼','滴耳','鼻用','吸入'],
    duration:['3 天','5 天','7 天','10 天','14 天'],
  }
  let sourced:string[]=[]
  if(reference){
    if(field==='dosage')sourced=reference.doses
    if(field==='frequency')sourced=reference.counts.map(n=>n===0?'仅一次':'每日 '+n+' 次')
    if(field==='route')sourced=[reference.route]
    if(field==='duration')sourced=reference.counts[0]===0?['本次发作']:
      Array.from({length:reference.maxDays-reference.minDays+1},(_,i)=>(reference.minDays+i)+' 天')
  }
  return [...new Set([...sourced,...(common[field]??[])])]
}
const decision=ref<import('../api/rx').Review|null>(null)
const dxName=computed(()=>dxList.value.find(d=>d.diagnosisId===dxId.value)?.diagnosisName)
const complaintField=ref<HTMLInputElement>()
const illnessField=ref<HTMLTextAreaElement>()
const drugField=ref<HTMLInputElement>()
function focusClinical(){
  const field=info.chiefComplaint.trim()?illnessField.value:complaintField.value
  field?.focus()
  error.value='请先补充'+(info.chiefComplaint.trim()?'现病史':'主诉')
}
const ready=computed(()=>!!(dxId.value&&info.chiefComplaint.trim()&&info.presentIllness.trim()))
watch([info,dxId],()=>{candidates.value=[];excludedCandidates.value=[];decision.value=null;error.value=''}, {deep:true})
watch([info,dxId,lines],()=>{check.value=undefined;checkFailed.value=false},{deep:true,flush:'sync'})
async function rank(){
  if(dirty.value&&!windowConfirm())return
  phase.value='推荐中…'
  candidates.value=[]
  excludedCandidates.value=[]
  try{
    const result=await rx.rank({clinical:{...info},diagnosisId:dxId.value})
    candidates.value=result.recommendations
    excludedCandidates.value=result.excluded
    selectedDrugs.value=candidates.value.map(candidate=>candidate.drug.drugId)
  }
  finally{phase.value=''}
}
async function compose(){
  if(!selectedDrugs.value.length)throw Error('请先选择建议清单中的药品')
  const body={clinical:{...info},diagnosisId:dxId.value,drugIds:[...selectedDrugs.value]}
  phase.value='起草中…'
  try{
    if(dirty.value&&!windowConfirm())return
    const current=editing.value?order.value:undefined
    const result=await once(['ai-plan',body,current?.prescriptionId,current?.version],k=>current
      ?rx.recompose(current.prescriptionId,current.version,body,k):rx.compose(body,k))
    replace(result.prescription)
    excludedCandidates.value=[]
    decision.value=result.decision
    usage.value=result.usage
  }finally{phase.value=''}
}
const plan=()=>({encounterId:id,diagnosisId:dxId.value})
function add(d:DrugDTO) {
  if(lines.value.some(i=>i.drugId===d.drugId))return
  expanded.value=d.drugId
  keyword.value=""
  specifications[d.drugId]=d.specification
  lines.value.unshift({drugId:d.drugId,drugName:d.name,unit:d.unit,dosage:'',frequency:'',route:'',duration:'',quantity:''})
  check.value=undefined
  results.value=[]
}
function review(){
  run(async()=>{
    let current=order.value!
    check.value=undefined
    graphRisk.value=undefined
    checkFailed.value=false
    if(!lines.value.length)throw Error('请至少保留一个药品条目')
    for(const line of lines.value){
      line.quantity=normalizeQuantity(line.quantity)
      const missing=fields.find(f=>!line[f].trim())
      if(missing){expanded.value=line.drugId;throw Error('请填写「'+line.drugName+'」的'+names[missing])}
      if(!validQuantity(line.quantity)){
        expanded.value=line.drugId
        throw Error('「'+line.drugName+'」的总量须大于 0，可直接输入整数或最多三位小数')
      }
    }
    // A risk check refers to the current prescription, not an earlier recommendation list.
    candidates.value=[]
    excludedCandidates.value=[]
    checking.value=true
    try{
      if(dirty.value){
        current=await rx.edit(current.prescriptionId,current.version,lines.value)
        replace(current)
      }
      check.value=await rx.aiReview(current.prescriptionId,current.version,info)
    }catch(e){checkFailed.value=true;throw e}
    finally{checking.value=false}
  })
}
// Findings with a matched prescription drug are explained alongside the graph;
// keep unmatched findings here so that no warning is lost.
const unmatchedFindings=computed(()=>check.value?.modelReview?.findings
  .filter(f=>!f.drugs.some(name=>lines.value.some(line=>line.drugName===name)))
  .map(f=>[f.drugs.join('、'),f.reason].filter(Boolean).join('：'))??[])
const incomplete=computed(()=>!lines.value.length||lines.value.some(i=>!validQuantity(i.quantity)||[i.dosage,i.frequency,i.route,i.duration].some(v=>!v?.trim()||v.includes('待医生核定'))))
function save(){
  const o=order.value
  if(!o||incomplete.value||dirty.value||checkedRisk.value!=='PASS'||!window.confirm('确认提交处方 '+o.prescriptionId+' 的第 '+o.version+' 版？'))return
  run(async()=>replace(await once(['save',o.prescriptionId,o.version],key=>rx.save(o.prescriptionId,o.version,key))))
}
</script>

<template>
<div class="rx48">
  <header class="rx-header">
    <svg class="cross" viewBox="0 0 36 36" aria-hidden="true"><path d="M13 12V8h10v4M8 12h20v16H8zM14 20h8m-4-4v8" fill="none" stroke="white" stroke-width="2"/></svg>
    <div><small>云脑诊疗　/　门诊工作台</small><h1>处方助手</h1></div>
  </header>
  <main>
    <div v-if="error" role="alert" class="notice">{{error}} <button v-if="!visit" @click="load">重试</button></div>
    <div v-if="!visit && busy" class="card">正在读取就诊资料…</div>
    <fieldset v-if="visit" :disabled="busy">
      <section class="card summary">
        <strong>{{patient?.name}}</strong>
        <span>就诊编号 <b>{{id}}</b></span>
        <span>病历号 <b>{{patient?.medicalRecordNo}}</b></span>
        <span class="allergy" :class="{'has-allergy':!!profile?.allergies?.length}">过敏史 <b>{{profile?.allergies?.join('、')??'待核对'}}{{profile?.allergies?.length===0?'无':''}}</b></span>
        <span>当前用药 <b>{{profile?.currentMedications?.join('、')??'待核对'}}{{profile?.currentMedications?.length===0?'无':''}}</b></span>
        <em>{{active?'接诊中':visit.status==='WAITING'?'待接诊':'已结束'}}</em>
      </section>
      <div class="columns">
        <section class="card">
          <h2 class="clinical-title">临床信息</h2>
          <p class="past"><strong>既往史</strong><span>{{profile?.pastHistory||'待核对'}}</span></p>
          <template v-if="active">
            <p v-if="summaryError" role="alert">{{summaryError}}</p>
            <RecordHistory :patient="visit.patientId" :encounter="id" @cite="text=>{info.treatmentHistory=text;suggestions=[]}"/>
            <label v-if="info.treatmentHistory!==undefined">相关诊疗史<textarea v-model="info.treatmentHistory" @input="suggestions=[]"></textarea></label>
            <label>主诉<input ref="complaintField" v-model.trim="info.chiefComplaint" @input="suggestions=[]"></label>
            <label>现病史<textarea ref="illnessField" v-model.trim="info.presentIllness" @input="suggestions=[]"></textarea></label>
            <label>体格检查<input v-model.trim="info.physicalExamination" @input="suggestions=[]"></label>
            <DiagnosisEditor ref="diagnosisEditor" :suggestions="suggestions"
              :ready="!!(info.chiefComplaint && info.presentIllness)" @suggest="suggest" @approve="approve"/>
          </template>
          <div class="confirmed-group"><h2 class="confirmed-heading">已确认诊断</h2>
          <p v-if="!dxList.length">暂无诊断</p>
          <button v-for="d in uniqueDiagnoses" :key="dxKey(d)" class="choice dx-entry" :class="{selected:d.diagnosisId===dxId}" @click="d.diagnosisId!==dxId&&selectDx(d.diagnosisId)">
            <strong>{{d.diagnosisName}}</strong><span>{{d.diagnosisCode}}</span>
            <em v-if="dxId===d.diagnosisId" title="仅指当前处方关联的诊断">处方主诊断</em>
          </button>
          </div>
        </section>
        <section class="card rx-panel">
          <div class="rx-body" :class="{'has-recommendations':candidates.length||excludedCandidates.length}">
          <h2 class="detail-title">处方明细 <small v-if="dxName">· {{dxName}}</small> <small v-if="order">第 {{order.version}} 版 · {{order.status==='DRAFT'?'草稿':'已确认'}}</small>
            <EvidencePanel v-if="order" :key="order.prescriptionId+'-'+order.version" :order="order" :dirty="dirty"/>
          </h2>
          <div class="actions toolbar">
            <button v-for="o in orders" :key="o.prescriptionId" :class="{selected:o.prescriptionId===order?.prescriptionId}" @click="(!dirty||!order||windowConfirm())&&choose(o)">处方 {{o.prescriptionId}}</button>
            <div class="tools" v-if="active">
              <button :disabled="!dxId" @click="ready?run(rank):focusClinical()">{{phase==='推荐中…'?phase:'AI 推荐药品'}}</button>
              <button :disabled="!dxId" @click="selectedDrugs.length?run(manualDraft):drugField?.focus()">手动开方</button>
              <button class="primary" :disabled="!ready||!selectedDrugs.length" @click="run(compose)">{{phase==='起草中…'?phase:'AI 生成处方草稿'}}</button>
            </div>
          </div>
          <div v-if="active&&dxId" class="add-tools">
              <form class="actions" @submit.prevent="run(async()=>{results=await rx.drugs(keyword);if(!results.length) empty('未找到匹配的药品')})">
                <strong>添加药品</strong>
                <input ref="drugField" aria-label="药品名称或编码" v-model.trim="keyword" @input="results=[]" placeholder="药品名称或编码" required>
                <button>搜索药品</button>
              </form>
              <button class="choice" v-for="d in results" :disabled="lines.some(i=>i.drugId===d.drugId)" :key="d.drugId" @click="includeDrug(d)">＋ {{d.name}} · {{d.specification}}</button>
            </div>
          <div v-if="candidates.length||excludedCandidates.length" class="recommendation-results">
          <div v-for="(c,i) in candidates" :key="c.drug.drugId" class="hint recommendation-card">
            <div class="drug-pick"><label><input type="checkbox" v-model="selectedDrugs" :value="c.drug.drugId">{{i+1}}　{{c.drug.name}}</label>
            <button @click="rejectDrug(c.drug.drugId)">驳回</button></div><div>{{c.reason}}</div>
          </div>
          <p v-if="candidates.length" class="pick-note">{{selectedDrugs.length?'建议用药清单 · 已选 '+selectedDrugs.length+' 种':'建议用药清单 · 请至少选择一种药品'}}</p>
          </div>
          <div v-if="decision&&!dirty" class="hint"><b>方案依据　</b>{{decision.assessment}}<template v-if="decision.reviewPoints"><br><b>注意事项　</b>{{decision.reviewPoints}}</template></div>
          <div v-if="!order&&!candidates.length" class="sheet">
            <table><thead><tr><th>序号</th><th>药品与规格</th><th>用法用量</th><th>总量</th></tr></thead></table>
            <p class="empty-rx">{{!dxId?'等待医生确认诊断':ready?'可根据已确认诊断推荐药品':'请补充主诉和现病史'}}</p>
          </div>
          <template v-if="order">
            <div class="sheet">
              <table aria-label="处方药品">
                <thead>
                  <tr><th>序号</th><th>药品与规格</th><th>用法用量</th><th>总量</th><th v-if="editing">操作</th></tr>
                </thead>
                <tbody v-for="(line,i) in lines" :key="line.drugId">
                  <tr :id="'rx-item-'+line.drugId" :class="{focused:focusName===line.drugName}">
                    <td>{{i+1}}</td>
                    <td><button class="drug-link" @click="focusName=line.drugName;graph?.pick(line.drugName)">{{line.drugName}}</button><span class="spec">{{specifications[line.drugId]}}</span></td>
                    <td>{{[line.route,line.dosage,line.frequency,line.duration].filter(Boolean).join(' · ')||'待填写'}}</td>
                    <td>{{validQuantity(line.quantity)?normalizeQuantity(line.quantity)+' '+line.unit:'待填写'}}</td>
                    <td v-if="editing">
                      <button :aria-expanded="expanded===line.drugId" @click="expanded=expanded===line.drugId?undefined:line.drugId">{{expanded===line.drugId?'收起':'编辑'}}</button>
                      <button class="remove" @click="lines.splice(i,1);check=undefined">移除</button>
                    </td>
                  </tr>
                  <tr v-if="editing&&expanded===line.drugId">
                    <td colspan="5" class="editor">
                      <div class="inputs">
                        <label v-for="f in fields" :key="f">{{names[f]}}{{f==='quantity'?'（'+line.unit+'）':''}}
                          <input v-model.trim="line[f]" :list="suggestionsFor(line,f).length?'ref-'+f:undefined"
                            :inputmode="f==='quantity'?'decimal':undefined" @input="updateUsage(line,f)"
                            @blur="f==='quantity'&&(line.quantity=normalizeQuantity(line.quantity))">
                          <datalist v-if="suggestionsFor(line,f).length" :id="'ref-'+f">
                            <option v-for="v in suggestionsFor(line,f)" :key="v" :value="v"/>
                          </datalist>
                        </label>
                      </div>
                    </td>
                  </tr>
                </tbody>
              </table>
              <p v-if="!lines.length">暂无药品</p>
            </div>
            <div class="totals"><span>合计 <strong>{{lines.length}}</strong> 种药品</span><b>{{totals}}</b></div>
            <p v-if="order.confirmedAt">确认时间　{{new Date(order.confirmedAt).toLocaleString('zh-CN',{timeZone:'Asia/Shanghai'})}}</p>
          </template>
          </div>
          <footer v-if="editing">
              <div v-if="!checkedRisk" class="pending"><b>用药审核</b><span>{{pendingLabel}}</span></div>
              <div v-else class="notice" :class="{pass:checkedRisk==='PASS',blocked:checkedRisk==='BLOCK'}" role="status">
                <strong>{{labels[checkedRisk]}}</strong>
                <span v-if="checkedRisk==='BLOCK' && check?.modelReview===null"> · 复核未完成</span>
                <div v-for="note in unmatchedFindings" :key="note">{{note}}</div>
              </div>
              <div class="actions end">
                <button @click="review">{{dirty?'保存修改并复查':'检查用药风险'}}</button>
                <button class="primary" :disabled="incomplete||dirty||checkedRisk!=='PASS'" @click="save">{{incomplete?'请先核定用法用量':'确认保存处方'}}</button>
              </div>
          </footer>
        </section>
      </div>
      <RetrievalGraph v-if="patient && (candidates.some(c=>c.reason!=='医生添加') || excludedCandidates.length)" :diagnosis="dxName || '已确认诊断'" :items="candidates" :excluded="excludedCandidates"/>
      <GraphPanel v-else-if="order&&patient&&checking" label="调整用药关系图高度">
        <h2>用药关系图</h2><p role="status">正在检查用药风险…</p>
      </GraphPanel>
      <RiskGraph v-else-if="order&&patient" ref="graph" :order="order" :patient="patient.name" :lines="lines" :review="!dirty?check:undefined"
        :dirty="dirty" :diagnosis="dxList.find(d=>d.diagnosisId===order?.diagnosisId)?.diagnosisName||'本次诊断'"
        @locate="locate" @summary="graphRisk=$event"/>
      <GraphPanel v-else-if="patient" label="调整用药关系图高度">
        <h2>用药关系图</h2>
        <div class="case-flow history-branches">
          <strong>{{patient.name}}</strong>
          <div><i>过敏史</i><strong :class="{'allergy-hit':profile?.allergies?.length}">{{profile?.allergies?.join('、')|| (profile?.allergies?'无':'待核对')}}</strong></div>
          <div><i>当前用药</i><strong>{{profile?.currentMedications?.join('、')|| (profile?.currentMedications?'无':'待核对')}}</strong></div>
          <div class="past-branch"><i>既往史</i><span>{{profile?.pastHistory||'待核对'}}</span></div>
        </div>
        <div class="case-flow" v-if="dxName"><strong>{{dxName}}</strong><i>待选药品</i><strong v-for="c in candidates" :key="c.drug.drugId">{{c.drug.name}}</strong><span v-if="!candidates.length">待推荐</span></div>
      </GraphPanel>
    </fieldset>
  </main>
</div>
</template>
