<script setup lang="ts">
// 患者首页：功能入口统一从这里出发；挂号选择/确认页由挂号流程提供（待合并后替换链接）。
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { useAuthStore } from '../stores/auth'
import { queries, type S } from '../api/queries'
import PageHeader from '../components/PageHeader.vue'

const router = useRouter()
const auth = useAuthStore()

const busy = ref(false)
const error = ref('')
const profile = ref<S['PatientDTO']>()

// 全部入口已接通对应页面；会话摘要由导诊契约提供，挂号流程页由 triage 模块提供。
const entries = [
  { title: 'AI 导诊', desc: '与导诊助手对话，智能推荐科室与医生', to: '/triage/chat' },
  { title: '直接挂号', desc: '选择科室、医生与排班，直接预约号源', to: '/triage/booking' },
  { title: '我的就诊', desc: '查看历史挂号记录与就诊状态', to: '/patient/visits' },
  { title: '历史导诊', desc: '回看历史导诊会话与导诊报告', to: '/patient/triage-history' },
  { title: '个人中心', desc: '查看个人资料与患者档案', to: '/patient/profile' },
]

const genderLabel = (gender: S['Gender']) => gender === 'MALE' ? '男' : gender === 'FEMALE' ? '女' : '未知'

async function load() {
  if (!auth.user?.patientId) return
  profile.value = await queries.patient(auth.user.patientId)
}

function fail(e: unknown) {
  error.value = isAxiosError(e)
    ? e.response?.data?.message || '基础信息读取失败，请检查登录状态与联调环境'
    : e instanceof Error ? e.message : '操作失败'
}

onMounted(async () => {
  busy.value = true
  error.value = ''
  try { await load() } catch (e) { fail(e) } finally { busy.value = false }
})

function leave() {
  auth.logout()
  router.replace('/login')
}
</script>

<template>
  <main class="base">
    <PageHeader title="患者首页" :user-name="profile?.name">
      <template #actions>
        <button @click="leave">退出登录</button>
      </template>
    </PageHeader>

    <div v-if="error" class="banner error" role="alert">{{ error }}</div>
    <div v-else-if="busy" class="banner" role="status">正在读取基础信息…</div>

    <section>
      <h2>你好，{{ profile?.name || auth.user?.userId }}</h2>
      <p v-if="profile">
        病历号 {{ profile.medicalRecordNo }} · 患者编号 {{ profile.patientId }} · {{ genderLabel(profile.gender) }}
      </p>
      <p v-else>基础资料读取中或暂不可用，功能入口不受影响。</p>
    </section>

    <h2>功能入口</h2>
    <div class="grid">
      <button v-for="entry in entries" :key="entry.title" class="entry" @click="router.push(entry.to)">
        <strong>{{ entry.title }}</strong>
        <small>{{ entry.desc }}</small>
      </button>
    </div>
  </main>
</template>

<style scoped>
.grid { margin-bottom:16px }
.entry:hover:enabled { background:#e7f4f0 }
</style>
<style scoped src="./workspace.css"></style>
