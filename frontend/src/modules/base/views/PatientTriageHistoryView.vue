<script setup lang="ts">
// 历史导诊：患者回看自己的导诊会话与已生成的导诊摘要（GET /triage/sessions 契约）。
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { queries, type S } from '../api/queries'
import { SESSION_STATUS_LABEL, fmtDateTime } from './format'

const router = useRouter()

const rows = ref<S['SessionHistoryItem'][]>([])
const selected = ref<S['SessionHistoryItem']>()
const summary = ref<S['TriageSummaryDTO']>()
const summaryBusy = ref(false)
const summaryError = ref('')
const departments = ref<Record<string, string>>({})
const busy = ref(false)
const error = ref('')

// 快速切换会话时丢弃过期响应，防止旧摘要覆盖当前选中会话。
let loadSeq = 0
let selectSeq = 0

const deptName = (id?: string) => id ? departments.value[id] || id : '未推荐'
const queueEmpty = computed(() => !busy.value && !rows.value.length)

async function load() {
  const seq = ++loadSeq
  selectSeq++
  busy.value = true
  error.value = ''
  try {
    const items = await queries.sessions()
    if (seq !== loadSeq) return
    rows.value = items
    selected.value = undefined
    summary.value = undefined
  } catch (e) {
    if (seq !== loadSeq) return
    error.value = isAxiosError(e)
      ? e.response?.data?.message || '历史会话读取失败，请检查登录状态与联调环境'
      : e instanceof Error ? e.message : '操作失败'
  } finally {
    if (seq === loadSeq) busy.value = false
  }
}

async function select(row: S['SessionHistoryItem']) {
  const seq = ++selectSeq
  selected.value = row
  summary.value = undefined
  summaryError.value = ''
  // 先重置加载态再分支：切到采集中会话会提前返回，而在途旧请求的 finally 因序号过期不会重置。
  summaryBusy.value = false
  if (row.status !== 'SUMMARIZED') {
    summaryError.value = '该会话还在采集中，尚未生成导诊摘要。'
    return
  }
  summaryBusy.value = true
  try {
    const found = await queries.sessionSummary(row.sessionId)
    if (seq !== selectSeq) return
    summary.value = found
  } catch (e) {
    if (seq !== selectSeq) return
    summaryError.value = isAxiosError(e)
      ? e.response?.data?.message || '导诊摘要读取失败'
      : e instanceof Error ? e.message : '操作失败'
  } finally {
    if (seq === selectSeq) summaryBusy.value = false
  }
}

onMounted(async () => {
  try {
    departments.value = Object.fromEntries((await queries.departments()).map(d => [d.departmentId, d.name]))
  } catch { departments.value = {} }
  await load()
})
</script>

<template>
  <main class="base">
    <header>
      <div class="line">
        <div class="brand"><span aria-hidden="true">医</span></div>
        <h1>历史导诊</h1>
      </div>
      <button @click="router.push('/patient/home')">返回首页</button>
    </header>

    <div v-if="error" class="banner error" role="alert">{{ error }}</div>

    <div class="layout">
      <section>
        <h2>导诊会话</h2>
        <div class="line">
          <button class="row" :disabled="busy" @click="load">刷 新</button>
        </div>
        <p v-if="busy" role="status">正在读取历史会话…</p>
        <p v-else-if="queueEmpty" class="blank">还没有导诊记录，去首页发起 AI 导诊吧。</p>
        <button v-else v-for="row in rows" :key="row.sessionId" class="row"
          :class="{ selected: selected?.sessionId === row.sessionId }" @click="select(row)">
          {{ fmtDateTime(row.createdAt) }} · {{ SESSION_STATUS_LABEL[row.status] }} ·
          {{ row.chiefComplaint || '未提供主诉' }}
        </button>
      </section>

      <section v-if="selected">
        <h2>导诊摘要</h2>
        <dl>
          <dt>会话编号</dt><dd>{{ selected.sessionId }}</dd>
          <dt>开始时间</dt><dd>{{ fmtDateTime(selected.createdAt) }}</dd>
          <dt>状态</dt><dd>{{ SESSION_STATUS_LABEL[selected.status] }}</dd>
        </dl>
        <template v-if="summary">
          <dl>
            <dt>主诉</dt><dd>{{ summary.chiefComplaint }}</dd>
            <dt>症状</dt><dd>{{ summary.symptoms.join('、') }}</dd>
            <dt>持续时间</dt><dd>{{ summary.duration || '未提供' }}</dd>
            <dt>建议科室</dt><dd>{{ deptName(summary.recommendedDepartmentId) }}</dd>
          </dl>
        </template>
        <p v-else-if="summaryBusy" role="status">正在读取导诊摘要…</p>
        <p v-else-if="summaryError" class="banner error" role="alert">{{ summaryError }}</p>
      </section>

      <section v-else class="blank">
        <p>请在左侧选择一次导诊会话查看摘要。</p>
      </section>
    </div>
  </main>
</template>

<style scoped src="./workspace.css"></style>
