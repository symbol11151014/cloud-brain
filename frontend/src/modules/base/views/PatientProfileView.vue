<script setup lang="ts">
// 个人中心：展示本人患者档案与账号信息；资料修改接口尚未开放（交接文档第 9 节）。
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { isAxiosError } from 'axios'
import { useAuthStore } from '../stores/auth'
import { queries, type S } from '../api/queries'
import { ageOf, genderLabel } from './format'
import PageHeader from '../components/PageHeader.vue'

const router = useRouter()
const auth = useAuthStore()

const profile = ref<S['PatientDTO']>()
const busy = ref(false)
const error = ref('')

const birthText = () => profile.value ? `${profile.value.birthDate}（${ageOf(profile.value.birthDate)}）` : '—'

function leave() {
  auth.logout()
  router.replace('/login')
}

onMounted(async () => {
  if (!auth.user?.patientId) return
  busy.value = true
  error.value = ''
  try {
    profile.value = await queries.patient(auth.user.patientId)
  } catch (e) {
    error.value = isAxiosError(e)
      ? e.response?.data?.message || '患者档案读取失败，请检查登录状态与联调环境'
      : e instanceof Error ? e.message : '操作失败'
  } finally { busy.value = false }
})
</script>

<template>
  <main class="base">
    <PageHeader title="个人中心" :user-name="profile?.name">
      <template #actions>
        <button @click="router.push('/patient/home')">返回首页</button>
      </template>
    </PageHeader>

    <div v-if="busy" class="banner" role="status">正在读取个人档案…</div>
    <div v-else-if="error" class="banner error" role="alert">{{ error }}</div>

    <section>
      <h2>基础档案</h2>
      <dl>
        <dt>姓名</dt><dd>{{ profile?.name || '—' }}</dd>
        <dt>性别</dt><dd>{{ profile ? genderLabel(profile.gender) : '—' }}</dd>
        <dt>出生日期</dt><dd>{{ birthText() }}</dd>
        <dt>病历号</dt><dd>{{ profile?.medicalRecordNo || '—' }}</dd>
        <dt>患者编号</dt><dd>{{ profile?.patientId || '—' }}</dd>
      </dl>
    </section>

    <section>
      <h2>账号信息</h2>
      <dl>
        <dt>账号编号</dt><dd>{{ auth.user?.userId }}</dd>
        <dt>角色</dt><dd>{{ auth.user?.role === 'PATIENT' ? '患者' : '医生' }}</dd>
      </dl>
    </section>

    <section>
      <h2>资料维护</h2>
      <p>患者资料修改接口尚未开放，当前仅支持查看；开放后本页将提供编辑入口。</p>
      <div class="actions">
        <button @click="leave">退出登录</button>
      </div>
    </section>
  </main>
</template>

<style scoped src="./workspace.css"></style>
