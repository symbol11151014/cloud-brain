<script setup lang="ts">
// 我的就诊：患者查看本人全部挂号与就诊状态，点击进入挂号详情。
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { queries, type S } from '../api/queries'
import { displayStatus, slotText } from './format'

const router = useRouter()

const STATUSES = [
  { value: '', label: '全部' },
  { value: 'WAITING', label: '候诊中' },
  { value: 'IN_PROGRESS', label: '接诊中' },
  { value: 'COMPLETED', label: '已完成' },
]

const status = ref('')
const rows = ref<S['EncounterQueueItemDTO'][]>([])
const busy = ref(false)
const error = ref('')

// 快速切换筛选时丢弃过期响应，防止旧列表覆盖新筛选结果。
let loadSeq = 0

async function load() {
  const seq = ++loadSeq
  busy.value = true
  error.value = ''
  try {
    const items = await queries.encounters(status.value || undefined)
    if (seq !== loadSeq) return
    rows.value = items
  } catch (e) {
    if (seq !== loadSeq) return
    error.value = isAxiosError(e)
      ? e.response?.data?.message || '就诊记录读取失败，请检查登录状态与联调环境'
      : e instanceof Error ? e.message : '操作失败'
  } finally {
    if (seq === loadSeq) busy.value = false
  }
}

onMounted(load)
</script>

<template>
  <main class="base">
    <header>
      <div class="line">
        <div class="brand"><span aria-hidden="true">医</span></div>
        <h1>我的就诊</h1>
      </div>
      <button @click="router.push('/patient/home')">返回首页</button>
    </header>

    <div v-if="error" class="banner error" role="alert">{{ error }}</div>

    <section>
      <h2>就诊记录</h2>
      <div class="line filter">
        <button v-for="item in STATUSES" :key="item.label" class="row"
          :class="{ selected: status === item.value }" @click="status = item.value; load()">
          {{ item.label }}
        </button>
        <button class="row" :disabled="busy" @click="load">刷 新</button>
      </div>
      <p v-if="busy" role="status">正在读取就诊记录…</p>
      <p v-else-if="!rows.length" class="blank">还没有就诊记录，去首页挂号或导诊吧。</p>
      <button v-else v-for="row in rows" :key="row.encounterId" class="row"
        @click="router.push('/patient/visits/' + row.encounterId)">
        {{ slotText(row.visitDate, row.timeSlot) }} · {{ row.departmentName }} · 第 {{ row.queueNumber }} 号 ·
        {{ displayStatus(row.visitDate, row.status) }}
      </button>
    </section>
  </main>
</template>

<style scoped>
.line.filter { margin-top:0; flex-wrap:wrap }
</style>
<style scoped src="./workspace.css"></style>
