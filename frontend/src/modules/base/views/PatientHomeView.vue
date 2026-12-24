<script setup lang="ts">
// 患者首页：功能入口统一从这里出发；挂号选择/确认页由挂号流程提供（待合并后替换链接）。
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { useAuthStore } from '../stores/auth'
import { queries, type S } from '../api/queries'

const router = useRouter()
const auth = useAuthStore()

const busy = ref(false)
const error = ref('')
const profile = ref<S['PatientDTO']>()

// 目标页面尚未上线的入口先落到建设中占位页，路径在 PR 中同步给对应同学。
const entries = [
  { title: 'AI 导诊', desc: '与导诊助手对话，智能推荐科室与医生', to: '/building?from=AI 导诊' },
  { title: '直接挂号', desc: '选择科室、医生与排班，直接预约号源', to: '/building?from=直接挂号' },
  { title: '我的就诊', desc: '查看历史挂号记录与就诊状态', to: '/building?from=我的就诊' },
  { title: '历史导诊', desc: '回看历史导诊会话与导诊报告', to: '/building?from=历史导诊' },
  { title: '个人中心', desc: '维护个人资料与患者档案', to: '/building?from=个人中心' },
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
    <header>
      <div class="line">
        <div class="brand"><span aria-hidden="true">医</span></div>
        <h1>患者首页</h1>
      </div>
      <button @click="leave">退出登录</button>
    </header>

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
