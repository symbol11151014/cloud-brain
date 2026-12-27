<script setup lang="ts">
import {computed,reactive,ref,watch} from 'vue'
import type {Suggestion} from '../api/rx'
import directory from './diagnoses.json'

const props=defineProps<{suggestions:Suggestion[];ready:boolean}>()
const emit=defineEmits<{
  suggest:[]
  approve:[entries:{diagnosisName:string;diagnosisCode:string}[]]
}>()
const diagnosis=reactive({diagnosisCode:'',diagnosisName:''})
function distinctSuggestions(rows:Suggestion[]){
  const unique=new Map<string,Suggestion>()
  for(const row of rows){
    const key=row.diagnosisName.replace(/\s/g,'')
    const previous=unique.get(key)
    const known=directory.find(d=>d.slice(1).includes(key))?.[0]
    if(!previous || row.diagnosisCode===known)unique.set(key,row)
    else if(previous.diagnosisCode!==row.diagnosisCode && previous.diagnosisCode!==known)
      unique.set(key,{...previous,diagnosisCode:'',reason:'候选编码不一致，请编辑核对。'+previous.reason})
  }
  return [...unique.values()]
}
const suggestions=computed(()=>distinctSuggestions(props.suggestions))
const editDx=ref<number>()
const manualOpen=ref(false)
const suggestionsOpen=ref(true)
const checkedDx=ref<number[]>([])
const drafts=reactive<Record<number,{diagnosisName:string;diagnosisCode:string}>>({})
function toggleDx(i:number,s:Suggestion){
  if(checkedDx.value.includes(i)){
    checkedDx.value=checkedDx.value.filter(x=>x!==i)
    if(editDx.value===i)editDx.value=undefined
    delete drafts[i]
  }else{
    drafts[i]={diagnosisName:s.diagnosisName,diagnosisCode:s.diagnosisCode||''}
    checkedDx.value.push(i)
  }
}
function renameDx(i:number,name:string){
  const row=drafts[i]
  row.diagnosisName=name
  const original=suggestions.value[i]
  row.diagnosisCode=name===original?.diagnosisName?original.diagnosisCode||'':directory.find(r=>r.slice(1).includes(name))?.[0]||''
}
watch(suggestions,()=>{
  suggestionsOpen.value=true
  checkedDx.value=[]
  editDx.value=undefined
  for(const key of Object.keys(drafts))delete drafts[Number(key)]
})
let autoCode=''
watch(()=>diagnosis.diagnosisName,name=>{
  const matches=directory.filter(row=>row.slice(1).includes(name))
  const code=matches.length===1?matches[0][0]:''
  if(code||diagnosis.diagnosisCode===autoCode)diagnosis.diagnosisCode=code
  autoCode=code
},{flush:'sync'})
const manualStarted=computed(()=>!!(diagnosis.diagnosisCode||diagnosis.diagnosisName))
function approve(){
  const entries=checkedDx.value.map(i=>({...drafts[i]}))
  if(manualStarted.value)entries.push({...diagnosis})
  emit('approve',entries)
}
function reset(){
  suggestionsOpen.value=false
  checkedDx.value=[]
  editDx.value=undefined
  manualOpen.value=false
  diagnosis.diagnosisCode=''
  diagnosis.diagnosisName=''
}
defineExpose({reset})
</script>

<template>
  <button class="assist" :disabled="!ready" @click="emit('suggest')">AI 辅助诊断</button>
  <button v-if="suggestions.length" type="button" class="manual-title suggestion-toggle" :aria-expanded="suggestionsOpen" @click="suggestionsOpen=!suggestionsOpen">{{suggestionsOpen?'收起诊断建议':'查看诊断建议'}}</button>
  <div v-for="(s,i) in (suggestionsOpen?suggestions:[])" :key="i" class="dx-pick">
    <div class="dx-top">
      <label><input type="checkbox" :checked="checkedDx.includes(i)" @change="toggleDx(i,s)">
        <b>{{checkedDx.includes(i)?drafts[i].diagnosisName:s.diagnosisName}}
          <small class="dx-code">{{checkedDx.includes(i)?drafts[i].diagnosisCode:s.diagnosisCode}}</small>
        </b>
      </label>
      <button type="button" v-if="checkedDx.includes(i)" :aria-expanded="editDx===i" @click="editDx=editDx===i?undefined:i">{{editDx===i?'收起':'编辑'}}</button>
    </div>
    <div>{{s.reason}}</div>
    <div v-if="editDx===i&&checkedDx.includes(i)" class="dx-fields">
      <label>诊断名称<input list="dx-names" :value="drafts[i].diagnosisName" @change="renameDx(i,($event.target as HTMLInputElement).value.trim())"></label>
      <label class="dx-code">诊断编码<input v-model.trim="drafts[i].diagnosisCode"></label>
    </div>
  </div>
  <button type="button" class="manual-title" :aria-expanded="manualOpen" @click="manualOpen=!manualOpen">{{manualOpen?'收起':manualStarted?'编辑 · '+diagnosis.diagnosisName+' '+diagnosis.diagnosisCode:'＋ 添加诊断'}}</button>
  <div v-show="manualOpen" class="dx-fields">
    <label>诊断名称<input list="dx-names" v-model.trim="diagnosis.diagnosisName"></label>
    <datalist id="dx-names"><option v-for="row in directory" :key="row[0]" :value="row[1]"/></datalist>
    <label class="dx-code">诊断编码<input v-model.trim="diagnosis.diagnosisCode"></label>
  </div>
  <button class="primary approve" :disabled="!checkedDx.length&&!manualStarted" @click="approve">确认诊断</button>
</template>

<style scoped>
.dx-top{display:flex;align-items:center;justify-content:space-between}
.dx-top button{background:transparent;border:0;color:var(--rx-action);padding:2px 6px;min-height:0}
.dx-pick .dx-fields{margin-top:8px}
.rx48 .columns>.card:first-child .dx-pick .dx-fields label{display:block;white-space:nowrap}
.dx-fields{display:grid;grid-template-columns:minmax(0,2fr) minmax(100px,1fr);gap:12px}
.dx-fields label{min-width:0}
.dx-code,.dx-code input{color:var(--rx-muted);font-weight:400}
</style>
