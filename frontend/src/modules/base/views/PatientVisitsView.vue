<script setup lang="ts">
// 我的就诊：患者查看本人全部挂号与就诊状态，点击进入挂号详情。
// 筛选为横向分段控件，记录按"科室 + 状态标签 / 日期时段号序"分层展示（视觉规范 2026-12-28）。
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { queries, type S } from '../api/queries'
import { displayStatus, slotText, statusBadgeClass } from './format'
import PageHeader from '../components/PageHeader.vue'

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
    <PageHeader title="我的就诊">
      <template #actions>
        <button @click="router.push('/patient/home')">返回首页</button>
      </template>
    </PageHeader>

    <div v-if="error" class="banner error" role="alert">{{ error }}</div>

    <section>
      <h2>就诊记录</h2>
      <div class="toolbar">
        <div class="segments" role="group" aria-label="状态筛选">
          <button v-for="item in STATUSES" :key="item.label" class="segment"
            :class="{ active: status === item.value }" @click="status = item.value; load()">
            {{ item.label }}
          </button>
        </div>
        <button class="icon-btn" aria-label="刷新" :disabled="busy" @click="load">↻</button>
      </div>
      <p v-if="busy" role="status">正在读取就诊记录…</p>
      <p v-else-if="!rows.length" class="blank">还没有就诊记录，去首页挂号或导诊吧。</p>
      <button v-else v-for="row in rows" :key="row.encounterId" class="visit-card"
        @click="router.push('/patient/visits/' + row.encounterId)">
        <span class="visit-top">
          <strong>{{ row.departmentName }}</strong>
          <span class="badge" :class="statusBadgeClass(row.visitDate, row.status)">
            {{ displayStatus(row.visitDate, row.status) }}
          </span>
        </span>
        <span class="visit-meta">{{ slotText(row.visitDate, row.timeSlot) }} · 第 {{ row.queueNumber }} 号</span>
      </button>
    </section>
  </main>
</template>

<style scoped>
/* 手机屏：工具栏单行，分段横向滑动、刷新固定右端（不换行堆叠）。 */
.toolbar { display:flex; align-items:center; gap:12px; margin-bottom:16px }
.segments { flex:1; display:flex; gap:8px; overflow-x:auto; scrollbar-width:none; -webkit-overflow-scrolling:touch }
.segments::-webkit-scrollbar { display:none }
.segment { flex:0 0 auto; padding:6px 14px; border-radius:999px; font-size:13px; background:#fbfdfe }
.segment.active { background:#116e65; color:white; border-color:#116e65; font-weight:600 }
.icon-btn { flex:0 0 auto; width:36px; height:36px; padding:0; border-radius:50%; font-size:16px; display:grid; place-items:center }
.visit-card { display:block; width:100%; text-align:left; margin-top:10px; padding:12px 16px; white-space:normal }
.visit-top { display:flex; justify-content:space-between; align-items:center; gap:12px }
.visit-top strong { font-size:15px }
.visit-meta { display:block; margin-top:4px; font-size:13px; color:#58717e }
</style>
<style scoped src="./workspace.css"></style>
