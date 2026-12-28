<script setup lang="ts">
import { computed, ref } from 'vue'

type Field = 'assessment' | 'chiefComplaint' | 'presentIllness' | 'treatmentHistory' | 'physicalExamination'
type Entry = { title:string; field:Field; text:string }
const props = defineProps<{ doctor:string }>()
const emit = defineEmits<{ insert:[field:Field,text:string] }>()
const labels = {assessment:'诊疗意见',chiefComplaint:'主诉',presentIllness:'现病史',treatmentHistory:'治疗情况',physicalExamination:'体格检查'}
const presets:Entry[] = [
  {title:'初诊记录',field:'assessment',text:'病情概述：【待填写】\n诊疗意见：【待填写】\n随访安排：【待填写】'},
  {title:'复诊记录',field:'assessment',text:'上次就诊后变化：【待填写】\n本次评估：【待填写】\n后续安排：【待填写】'},
  {title:'现病史提纲',field:'presentIllness',text:'起病时间及经过：【待填写】\n伴随症状：【待填写】\n既往处理：【待填写】'},
  {title:'资料待核实',field:'treatmentHistory',text:'既往治疗资料待核实。'}
]
// 只存医生主动编写的通用短语。绝不从病历正文提取或自动收藏内容。
const key = 'emr.phrases.v1.'+props.doctor
const warning = ref('')
function read():Entry[] {
  try {
    const list = JSON.parse(localStorage.getItem(key) || '[]')
    if (Array.isArray(list) && list.every(x=> x && Object.hasOwn(labels,x.field) &&
      typeof x.title==='string' && typeof x.text==='string')) return list
    throw new Error()
  } catch { warning.value='本机短语暂不可用，仍可使用内置模板。'; return [] }
}
const mine=ref(read())
const index=ref(0)
const entries=computed(()=>presets.concat(mine.value))
const selected=computed(()=>entries.value[index.value])
const editing=ref<number>()
const draft=ref<Entry>({title:'',field:'assessment',text:''})
function edit(i:number) {
  editing.value=i
  draft.value=i<0 ? {title:'',field:'assessment',text:''} : {...mine.value[i]}
}
function persist(items:Entry[],next:number) {
  try {
    localStorage.setItem(key,JSON.stringify(items))
    mine.value=items
    index.value=next
    editing.value=undefined
    warning.value=''
  } catch {warning.value='无法保存，请检查浏览器存储权限。'}
}
function save() {
  const item={...draft.value,title:draft.value.title.trim(),text:draft.value.text.trim()}
  if(!item.title||!item.text){warning.value='请填写名称和内容。';return}
  if(mine.value.some((x,i)=>i!==editing.value&&x.title===item.title)){warning.value='常用语名称已存在。';return}
  const items=mine.value.slice()
  const i=editing.value===-1?items.length:editing.value!
  items[i]=item
  persist(items,presets.length+i)
}
function remove(){
  if(window.confirm('确定删除这条个人常用语？')) persist(mine.value.filter((_,i)=>i!==index.value-presets.length),0)
}
</script>
<template>
  <details class="library">
    <summary>病历模板与常用语</summary>
    <template v-if="editing===undefined">
      <select aria-label="选择病历模板" v-model="index"><option v-for="(e,i) in entries" :key="i" :value="i">{{ e.title }} · {{ labels[e.field] }}</option></select>
      <pre>{{ selected.text }}</pre>
      <button @click="emit('insert',selected.field,selected.text)">追加到{{ labels[selected.field] }}</button>
      <button @click="edit(-1)">新建常用语</button>
      <template v-if="index>=presets.length">
        <button @click="edit(index-presets.length)">编辑</button><button @click="remove">删除</button>
      </template>
    </template>
    <template v-else>
      <small>仅存本机浏览器。公共电脑请勿保存，切勿填写患者资料。</small>
      <input v-model="draft.title" maxlength="24" placeholder="常用语名称">
      <select v-model="draft.field" aria-label="插入栏目"><option v-for="(label,f) in labels" :value="f">{{ label }}</option></select>
      <textarea v-model="draft.text" maxlength="500" placeholder="只写通用内容，不含患者信息" />
      <button @click="save">保存常用语</button><button @click="editing=undefined;warning=''">取消</button>
    </template>
    <p role="status" v-if="warning">{{ warning }}</p>
  </details>
</template>
<style scoped>
.library{margin:0 0 12px;border:1px solid #cbdee7;background:#f5fafc;padding:12px;border-radius:9px}
summary{cursor:pointer;font-weight:bold;color:#076865}
select,input,button,textarea{box-sizing:border-box;font:inherit;border:1px solid #b8d4da;color:#224962;padding:7px 10px;border-radius:6px;background:white;margin-top:8px;max-width:100%}
button{color:#076865;margin-right:8px;cursor:pointer}button:hover{border-color:#008475}
textarea,select,input,small{display:block;width:100%}textarea{min-height:86px}
pre{font:inherit;white-space:pre-wrap;overflow-wrap:anywhere;margin:8px 0 0}
</style>
