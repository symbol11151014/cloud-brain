<script setup lang="ts">
// 挂号详情：就诊信息、挂号回执与医生信息；已完成就诊可跳转三组病历页查看。
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { queries, type S } from '../api/queries'
import { REG_STATUS_LABEL, STATUS_LABEL, displayStatus } from './format'

const props = defineProps<{ encounterId: string }>()
const router = useRouter()

const visit = ref<S['EncounterDTO']>()
const registration = ref<S['RegistrationDTO']>()
const doctor = ref<S['DoctorDTO']>()
const departments = ref<Record<string, string>>({})
const busy = ref(false)
const error = ref('')

const deptName = computed(() =>
  visit.value ? departments.value[visit.value.departmentId] || visit.value.departmentId : '')
// 详情接口不带出诊日期，从本人就诊列表补齐后按 visitDate + status 计算展示状态（WAITING 细分）。
// 列表查询失败或无匹配记录时不能把 WAITING 兜底成"候诊中"，否则未来预约/过期记录会被误判（PR #24 意见）。
const visitDate = ref('')
const dateState = ref<'loading' | 'ok' | 'missing'>('loading')
const display = computed(() => {
  if (!visit.value) return ''
  if (visit.value.status !== 'WAITING') return STATUS_LABEL[visit.value.status] ?? visit.value.status
  if (dateState.value === 'ok' && visitDate.value) return displayStatus(visitDate.value, 'WAITING')
  return '待确认就诊日期'
})

async function load() {
  busy.value = true
  error.value = ''
  visit.value = registration.value = doctor.value = undefined
  visitDate.value = ''
  dateState.value = 'loading'
  try {
    const detail = await queries.encounter(props.encounterId)
    visit.value = detail
    // 辅助信息个别失败不影响主信息展示。
    const jobs: Promise<unknown>[] = [
      queries.departments().then(rows => {
        departments.value = Object.fromEntries(rows.map(d => [d.departmentId, d.name]))
      }).catch(() => {}),
      queries.doctor(detail.doctorId).then(d => { doctor.value = d }).catch(() => {}),
      queries.encounters().then(rows => {
        visitDate.value = rows.find(row => row.encounterId === detail.encounterId)?.visitDate ?? ''
        dateState.value = visitDate.value ? 'ok' : 'missing'
      }).catch(() => {
        dateState.value = 'missing'
      }),
    ]
    if (detail.registrationId) {
      jobs.push(queries.registration(detail.registrationId).then(r => { registration.value = r }).catch(() => {}))
    }
    await Promise.allSettled(jobs)
  } catch (e) {
    error.value = isAxiosError(e)
      ? e.response?.status === 404 ? '就诊不存在，请核对编号。'
        : e.response?.status === 403 ? '无权查看该就诊，仅限本人或接诊医生。'
        : e.response?.data?.message || '就诊详情读取失败，请稍后重试'
      : e instanceof Error ? e.message : '操作失败'
  } finally { busy.value = false }
}

onMounted(load)
</script>

<template>
  <main class="base">
    <header>
      <div class="line">
        <div class="brand"><span aria-hidden="true">医</span></div>
        <h1>挂号详情</h1>
      </div>
      <button @click="router.push('/patient/visits')">返回我的就诊</button>
    </header>

    <div v-if="busy" class="banner" role="status">正在读取就诊详情…</div>
    <div v-else-if="error" class="banner error" role="alert">{{ error }}</div>

    <template v-if="visit">
      <section>
        <h2>就诊信息</h2>
        <dl>
          <dt>就诊编号</dt><dd>{{ visit.encounterId }}</dd>
          <dt>状态</dt><dd>{{ display }}</dd>
          <dt>科室</dt><dd>{{ deptName }}</dd>
          <dt>挂号编号</dt><dd>{{ visit.registrationId }}</dd>
          <dt>挂号状态</dt><dd>{{ registration ? REG_STATUS_LABEL[registration.status] ?? registration.status : '—' }}</dd>
          <dt>接诊医生</dt><dd>{{ doctor ? `${doctor.name}（${doctor.title}）` : visit.doctorId }}</dd>
        </dl>
        <small v-if="visit.status === 'WAITING' && dateState === 'loading'" class="note" role="status">
          正在确认就诊日期…
        </small>
        <small v-else-if="visit.status === 'WAITING' && dateState === 'missing'" class="note" role="alert">
          暂时无法确认就诊日期，状态可能不准确。
          <button class="row" :disabled="busy" @click="load">重新加载</button>
        </small>
      </section>

      <section v-if="doctor">
        <h2>医生简介</h2>
        <p>{{ doctor.name }} · {{ doctor.title }}</p>
        <p>擅长：{{ doctor.specialty }}</p>
      </section>

      <section>
        <h2>就诊提示</h2>
        <p v-if="display === '待确认就诊日期'">就诊日期确认中；确认后将区分候诊中、已预约或已过期。</p>
        <p v-else-if="display === '未就诊（已过期）'">该预约已过就诊日期且未就诊；如仍需就诊，请重新挂号。</p>
        <p v-else-if="display === '候诊中'">已挂号成功，正在候诊，请按号序耐心等待医生叫号。</p>
        <p v-else-if="display === '已预约'">预约成功，就诊当天可正常就诊，请留意时间。</p>
        <p v-else-if="visit.status === 'IN_PROGRESS'">就诊进行中，请配合医生完成问诊。</p>
        <p v-else>本次就诊已完成。</p>
        <div class="actions">
          <button v-if="visit.status === 'COMPLETED'" class="primary"
            @click="router.push('/record?encounterId=' + visit.encounterId)">
            查看病历
          </button>
        </div>
      </section>
    </template>
  </main>
</template>

<style scoped>
.note button { margin-top:6px; padding:4px 10px; font-size:13px; width:auto }
</style>
<style scoped src="./workspace.css"></style>
