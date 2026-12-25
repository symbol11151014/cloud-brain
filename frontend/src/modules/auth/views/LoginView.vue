<template>
  <div class="login-page">
    <el-card class="login-card">
      <template #header>
        <div class="login-header">
          <h2>云脑诊疗 · 登录</h2>
          <p>登录后即可使用 AI 导诊与在线挂号</p>
        </div>
      </template>
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        @keyup.enter="submit"
      >
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入用户名"
            autocomplete="username"
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="请输入密码"
            autocomplete="current-password"
          />
        </el-form-item>
        <el-button
          type="primary"
          class="login-button"
          :loading="loading"
          @click="submit"
        >
          登 录
        </el-button>
      </el-form>
    </el-card>
    <p class="login-note">本系统为教学演示环境，账号由系统管理员分配。</p>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useAuthStore } from '../stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ username: '', password: '' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
}

/** 校验回跳地址：只允许站内路径，拒绝 //（协议相对地址）、/login 与其他内容 */
function safeRedirect(target: unknown): string {
  if (
    typeof target === 'string'
    && target.startsWith('/')
    && !target.startsWith('//')
    && target !== '/login'
  ) {
    return target
  }
  return '/triage/chat'
}

async function submit() {
  if (loading.value) return // 防止回车/连点重复提交
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await auth.login({ username: form.username.trim(), password: form.password })
    ElMessage.success('登录成功')
    // 登录成功后回跳来源页面；来源不可信或缺失时进入导诊聊天页
    await router.replace(safeRedirect(route.query.redirect))
  } catch (error) {
    ElMessage.error(error instanceof Error ? error.message : '登录失败，请稍后重试')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 16px;
  background: var(--el-fill-color-light);
}

.login-card {
  width: 360px;
}

.login-header h2 {
  margin: 0 0 4px;
  font-size: 20px;
}

.login-header p {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.login-button {
  width: 100%;
}

.login-note {
  margin: 0;
  color: var(--el-text-color-secondary);
  font-size: 12px;
}
</style>
