<script setup lang="ts">
import { computed, ref } from 'vue'
import type { Revision, S } from '../api/records'

const props = defineProps<{ versions: Revision[] }>()
// 默认比较最早和最新的可用版本。下拉框使用数组下标，显示时使用真实版本号。
const left = ref(0)
const right = ref(props.versions.length - 1)
const changesOnly = ref(true)

// 把体征、诊断和处方转换成便于逐项阅读的文本，保留原始快照。
function fields(r: S['RecordResult']): Record<string, string> {
  const c = r.clinicalInfo
  return {
    主诉: c.chiefComplaint,
    现病史: c.presentIllness,
    现病治疗: c.treatmentHistory || '',
    体格检查: c.physicalExamination || '',
    体征: c.vitalSigns?.map(v => [v.name, v.value, v.unit].join(' ')).join('\n') || '',
    诊断: r.diagnoses.map(d => '#' + d.diagnosisId + ' ' + d.diagnosisCode + ' ' + d.diagnosisName).join('\n'),
    处方: r.prescriptions.map(p => '处方 #' + p.prescriptionId + ' 第 ' + p.version + ' 版\n' +
      p.items.map(i => [i.drugName, i.dosage, i.frequency, i.route, i.duration, i.quantity + i.unit].join(' ')).join('\n')).join('\n'),
    诊疗意见: r.assessment,
    状态: r.summary.status === 'ARCHIVED' ? '已归档' : '草稿',
  }
}
// 去掉两端相同的字符，只着色中间的修改范围。按字符遍历，避免拆开生僻字。
function changeRange(a:string,b:string) {
  const x=Array.from(a),y=Array.from(b)
  let start=0,end=0
  while(start<x.length && x[start]===y[start]) start++
  while(end<Math.min(x.length,y.length)-start && x[x.length-1-end]===y[y.length-1-end]) end++
  return {prefix:x.slice(0,start).join(''), removed:x.slice(start,x.length-end).join(''),
    added:y.slice(start,y.length-end).join(''), suffix:x.slice(x.length-end).join('')}
}
const rows = computed(() => {
  if(!props.versions.length) return []
  const before = fields(props.versions[left.value].snapshot)
  const after = fields(props.versions[right.value].snapshot)
  return Object.keys(before).map(label => ({
    label, ...changeRange(before[label]||'',after[label]||''), changed: before[label] !== after[label],
  }))
})
const count = computed(() => rows.value.filter(r => r.changed).length)
// 旧库可能缺少中间修订，用实际版本号和保存时间区分初稿、修订稿与归档稿。
function label(r: Revision) {
  const s = r.snapshot.summary
  const stage = s.version === 1 ? '初稿' : s.status === 'ARCHIVED' ? '归档' : '修订'
  return '第 ' + s.version + ' 版 · ' + stage + ' · ' + new Date(r.savedAt).toLocaleString('zh-CN')
}
</script>

<template>
  <div class="compare">
    <p v-if="versions.length < 2">目前只有一版，保存修改后即可比较。</p>
    <template v-else>
      <p v-if="versions.some((v,i) => v.snapshot.summary.version !== i+1)">早期版本记录不完整，仅展示可追溯的版本。</p>
      <div class="choices">
        <label>对比基准<select v-model="left"><option v-for="(v,i) in versions" :key="i" :value="i">{{ label(v) }}</option></select></label>
        <label>目标版本<select v-model="right"><option v-for="(v,i) in versions" :key="i" :value="i">{{ label(v) }}</option></select></label>
      </div>
      <button @click="[left,right]=[right,left]">交换版本</button>
      <label><input type="checkbox" v-model="changesOnly"> 只看差异（{{ count }} 项）</label>
      <p v-if="!count && changesOnly">两个版本的内容相同。</p>
      <template v-for="row in rows" :key="row.label">
        <div v-if="!changesOnly || row.changed">
          <h4>{{ row.label }}</h4>
          <div class="values" :class="{ changed: row.changed }">
            <div>{{ row.prefix }}<del v-if="row.removed">{{ row.removed }}</del>{{ row.suffix }}<span v-if="!row.prefix&&!row.removed&&!row.suffix">未记录</span></div>
            <div>{{ row.prefix }}<ins v-if="row.added">{{ row.added }}</ins>{{ row.suffix }}<span v-if="!row.prefix&&!row.added&&!row.suffix">未记录</span></div>
          </div>
        </div>
      </template>
    </template>
  </div>
</template>

<style scoped>
.compare { margin-top: 18px; font-size: 14px }
button {border:1px solid #bcd6da;border-radius:6px;padding:6px 12px;background:white;color:#08665d;cursor:pointer;margin-right:12px}
del {background:#ffd4bc;color:#832f1b} ins {background:#aeedce;color:#054c3f}
.choices, .values { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: 12px }
select { display:block; width:100%; padding:9px 5px; margin:6px 0 14px; color:inherit; background:white; border:1px solid #cadce0; border-radius:6px }
h4 { margin: 14px 0 6px }
.values div { padding:12px; background:#f4f7f9; white-space:pre-wrap; overflow-wrap:anywhere; border-radius:6px }
.changed div:first-child { background:#fff2e6 }
.changed div:last-child { background:#e6f7f0 }
@media(max-width:600px) { .choices,.values { grid-template-columns:1fr } .values div:first-child:before { content:'基准　';font-weight:bold } .values div:last-child:before { content:'目标　';font-weight:bold } }
</style>
