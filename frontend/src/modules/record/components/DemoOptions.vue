<script setup lang="ts">
import { ref } from 'vue'
const props = defineProps<{ id:string; disabled:boolean }>()
const message = ref('')
const pending = ref(false)
const options = [
  ['DRAFT','模拟未完成处方'],['CONFIRMED','恢复已确认处方'],
  ['TIMEOUT','下次质检超时'],['FAIL','下次完成就诊失败']
]
async function change(step:string, label:string) {
  pending.value = true
  try {
    const res = await fetch('/record-demo/'+props.id+'/'+step, { method:'POST',signal:AbortSignal.timeout(8000) })
    if (!res.ok) throw new Error()
    const result = await res.text()
    message.value = result.endsWith('已设置 '+step) ? '已设置：'+label+(step==='CONFIRMED'?'。请刷新来源并复核。':'') : result
  } catch { message.value='设置失败，请检查演示服务。' }
  finally { pending.value = false }
}
</script>
<template>
  <div class="controls">
    <details><summary>模拟异常</summary>
      <div><small>仅影响本次模拟就诊</small>
        <button v-for="[step,label] in options" :key="step" :disabled="disabled||pending" @click="change(step,label)">{{ label }}</button>
        <p role="status">{{ message }}</p>
      </div>
    </details>
    <a v-if="!disabled && !pending" href="/record-demo">返回首页</a>
  </div>
</template>
<style scoped>
.controls{display:flex;align-items:center;gap:22px;position:relative}
summary,a{color:white;cursor:pointer;text-underline-offset:4px}
details div{position:absolute;top:34px;right:0;background:white;color:#204657;padding:16px;z-index:8;width:220px;box-shadow:0 8px 24px #15395030;border-radius:12px}
button{display:block;margin-top:8px;cursor:pointer;border:1px solid #c3dadd;padding:8px;background:#eef8f8;width:100%;border-radius:6px;color:#075555}
p{margin:8px 0 0}
@media(max-width:800px){details div{right:auto;left:0}}
</style>
