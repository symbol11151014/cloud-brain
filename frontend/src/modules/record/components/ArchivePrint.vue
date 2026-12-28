<script setup lang="ts">
import { ref } from 'vue'
import type { S } from '../api/records'
defineProps<{ record:S['RecordResult'] }>()
const paper=ref<HTMLDialogElement>()
const visible=ref(false)
function show(){visible.value=true;paper.value?.showModal()}
function print(){ window.print() }
</script>
<template>
  <button class="print-btn" @click="show">打印预览</button>
  <Teleport to="body">
    <dialog class="emr-print" ref="paper" aria-label="已归档病历打印预览" @close="visible=false">
      <div class="toolbar"><span>已归档 · 浏览器排版</span><button @click="print">打印</button><button @click="paper?.close()">关闭打印预览</button></div>
      <article v-if="visible">
        <h1>云脑医院 · 门诊病历</h1>
        <p>就诊号 {{ record.summary.encounterId }}　患者 {{ record.summary.patientId }}　医生 {{ record.summary.doctorId }}</p>
        <small>病历号 {{ record.summary.recordId }}　版本 {{ record.summary.version }}　归档 {{ record.summary.archivedAt?.replace('T',' ') }}</small>
        <hr>
        <h3>主诉</h3>{{ record.clinicalInfo.chiefComplaint }}
        <h3>现病史</h3>{{ record.clinicalInfo.presentIllness }}
        <h3>治疗情况</h3>{{ record.clinicalInfo.treatmentHistory || '未提供' }}
        <h3>体格检查</h3>{{ record.clinicalInfo.physicalExamination || '未提供' }}
        <p v-for="v in record.clinicalInfo.vitalSigns">{{ v.name }}　{{ v.value }} {{ v.unit }}</p>
        <h3>确认诊断</h3>{{ record.diagnoses.map(d=>d.diagnosisName).join('、') || '未记录' }}
        <h3>确认处方</h3>
        <span v-if="!record.prescriptions.length">无已确认处方</span>
        <div v-for="rx in record.prescriptions" :key="rx.prescriptionId">
          <p v-for="i in rx.items">{{ [i.drugName,i.dosage,i.frequency,i.route,i.duration,i.quantity+i.unit].join(' · ') }}</p>
        </div>
        <h3>诊疗意见</h3>{{ record.assessment }}
      </article>
    </dialog>
  </Teleport>
</template>
<style scoped>
button{font:inherit;border:1px solid #c9dce0;background:#eff9f6;color:#08665d;border-radius:8px;padding:7px 12px;font-weight:600;cursor:pointer}
dialog{color:#183752;border:0;padding:0;width:min(860px,94vw);border-radius:12px;font:15px/1.7 "Microsoft YaHei",sans-serif}
dialog::backdrop{background:#062b4288}
.toolbar{position:sticky;top:0;background:#edf6fa;display:flex;align-items:center;gap:8px;padding:12px;flex-wrap:wrap}
.toolbar span{margin-right:auto}
article{padding:4% 7%;white-space:pre-line;overflow-wrap:anywhere}
h1{font-size:22px;text-align:center}h3{font-size:16px;break-after:avoid;margin:18px 0 0}p{margin:4px 0}
@media print{
  :global(body:has(dialog.emr-print[open]) > :not(dialog.emr-print[open])){display:none!important}
  dialog[open]{position:static;display:block;width:auto;max-width:none;max-height:none;height:auto;overflow:visible;color:black}
  dialog::backdrop{background:none}.toolbar{display:none}article{padding:0}
}
</style>
