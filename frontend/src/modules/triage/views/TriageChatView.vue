<template>
  <div class="triage-page">
    <header class="page-header">
      <div>
        <div class="eyebrow">在线分诊 · 智能辅助</div>
        <h2>AI 智能导诊</h2>
        <p class="sub">描述您的不适，我会协助整理症状并提供就诊科室参考</p>
      </div>
      <div class="header-actions">
        <el-button :disabled="sending" @click="newSession">新建会话</el-button>
        <el-button type="danger" plain :disabled="sending" @click="logout">退出登录</el-button>
      </div>
    </header>

    <el-alert
      v-if="errorMsg"
      type="error"
      :title="errorMsg"
      show-icon
      closable
      class="alert-card"
      @close="errorMsg = ''"
    >
      <template #default>
        <span>
          如遇紧急情况，请直接前往急诊或联系急救服务。
          <a class="help-link" href="#" @click.prevent="onHelp">联系工作人员</a>
        </span>
      </template>
    </el-alert>

    <el-card class="chat-card" shadow="never">
      <div class="chat-card-heading">
        <div class="section-icon">✚</div>
        <div>
          <b>症状沟通</b>
          <span class="muted">请尽量描述开始时间、部位和变化</span>
        </div>
        <span class="session-pill">{{ sessionId ? `会话 ${sessionId}` : '新会话' }}</span>
      </div>

      <el-scrollbar ref="scrollRef" height="430px" class="chat-scroll">
        <div v-if="bubbles.length === 0 && !loadingHistory" class="chat-empty">
          <div class="empty-icon">＋</div>
          <b>从描述当前不适开始</b>
          <p>例如：咳嗽三天，今天开始发热。</p>
        </div>

        <div
          v-for="bubble in bubbles"
          :key="bubble.id"
          class="chat-row"
          :class="bubble.sender === 'PATIENT' ? 'row-right' : 'row-left'"
        >
          <div v-if="bubble.sender === 'ASSISTANT'" class="avatar avatar-ai" aria-label="AI 导诊">医</div>
          <div class="message-column">
            <div class="message-meta">{{ bubble.sender === 'PATIENT' ? '我' : 'AI 导诊助手' }}</div>
            <div class="bubble" :class="bubble.sender === 'PATIENT' ? 'bubble-user' : 'bubble-ai'">
              <span>{{ bubble.content }}</span>
              <span v-if="bubble.typing" class="cursor">▌</span>
            </div>
            <el-button
              v-if="bubble.failed"
              size="small"
              type="warning"
              plain
              class="retry-btn"
              @click="retryFailed(bubble)"
            >
              发送失败，点击重试
            </el-button>
          </div>
          <div v-if="bubble.sender === 'PATIENT'" class="avatar avatar-user">我</div>
        </div>

        <div v-if="waitingReply" class="chat-row row-left">
          <div class="avatar avatar-ai">医</div>
          <div class="message-column">
            <div class="message-meta">AI 导诊助手</div>
            <div class="bubble bubble-ai thinking"><span></span><span></span><span></span></div>
          </div>
        </div>
      </el-scrollbar>

      <div class="quick-block">
        <span class="quick-label">试试这样描述</span>
        <div class="quick-row">
          <el-tag
            v-for="question in QUICK_QUESTIONS"
            :key="question"
            class="quick-tag"
            effect="plain"
            @click="sendQuick(question)"
          >
            {{ question }}
          </el-tag>
        </div>
      </div>
    </el-card>

    <div class="input-card">
      <el-input
        v-model="draft"
        type="textarea"
        :rows="2"
        resize="none"
        placeholder="请描述您的症状、持续时间或担心的问题…"
        :disabled="sending"
        @keydown.enter.exact.prevent="sendDraft"
      />
      <div class="input-actions">
        <span class="input-note">按 Enter 发送，Shift + Enter 换行</span>
        <div class="input-buttons">
          <el-button
            type="primary"
            plain
            :disabled="!sessionId || sending"
            :loading="reportLoading"
            @click="makeReport"
          >
            生成导诊报告
          </el-button>
          <el-button type="primary" :loading="sending" :disabled="!draft.trim()" @click="sendDraft">
            发送
          </el-button>
        </div>
      </div>
    </div>

    <el-card v-if="summary" class="report-card" shadow="never">
      <template #header>
        <div class="report-heading">
          <div class="report-icon">▤</div>
          <div>
            <b>导诊信息摘要</b>
            <span>AI 整理，仅供就诊分流参考</span>
          </div>
        </div>
      </template>

      <el-alert
        v-if="hasDanger"
        class="danger-alert"
        type="error"
        show-icon
        :closable="false"
        title="发现需要优先处理的危险信号"
        description="建议立即急诊就医，线上问诊不能替代急救。请勿等待线上回复。"
      />

      <div class="report-item">
        <span class="report-label">主诉</span>
        <span class="report-value">{{ summary.chiefComplaint || '尚未采集' }}</span>
      </div>
      <div class="report-item">
        <span class="report-label">症状标签</span>
        <div class="symptom-tags">
          <el-tag
            v-for="symptom in summary.symptoms"
            :key="symptom"
            :type="isDangerTag(symptom) ? 'danger' : symptomColor(symptom)"
            effect="light"
            round
          >
            {{ symptom }}
          </el-tag>
          <span v-if="summary.symptoms.length === 0" class="muted">尚未采集明确症状</span>
        </div>
      </div>
      <div v-if="summary.duration" class="report-item">
        <span class="report-label">持续时间</span>
        <span class="report-value">{{ summary.duration }}</span>
      </div>
      <div class="advice-note">
        <b>就诊建议</b>
        <p>{{ adviceText }}</p>
        <small>建议就诊前整理近期用药、既往病史及过敏情况；如症状突然加重，请及时线下就医。</small>
      </div>
      <el-button type="primary" :disabled="hasDanger" @click="goBooking">
        {{ hasDanger ? '请优先急诊就医' : '查看推荐并挂号' }}
      </el-button>
    </el-card>

    <p class="disclaimer">本页面为辅助分诊信息，不构成诊断或治疗建议；紧急情况请立即寻求线下急救。</p>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { createSession, getSummary, listMessages, sendMessage } from '../api/triage'
// 全局唯一登录态（PR #8 base 模块），导诊页面只读患者身份，不自带登录实现
import { useAuthStore } from '../../base/stores/auth'
import type { ChatBubble, TriageSummaryDTO } from '../types/triage'

const QUICK_QUESTIONS = [
  '咳嗽三天，今天开始发热',
  '胸口有点闷，有点心慌',
  '胃痛并伴有恶心',
  '最近睡眠不好，比较焦虑',
  '膝盖疼，上下楼梯更明显',
  '孩子发烧38度5，还拉肚子',
  '最近心慌手抖，吃得多还瘦',
]
// 当前患者编号：未登录或非患者身份返回空串，由全局认证守卫兜底，页面不自持身份判断
function currentPatientId(): string {
  return auth.user?.role === 'PATIENT' ? auth.user?.patientId || '' : ''
}

// 会话缓存按患者编号隔离：key 含 patientId，切换账号不会恢复其他患者的会话。
// 无患者身份时返回空串：停止一切会话缓存读写，避免多账号共用同一个 guest 缓存造成串号。
// 注意：登出时必须先取 key 再清登录态，否则 patientId 已清空、会删错 key。
function sessionKey(): string {
  const patientId = currentPatientId()
  return patientId ? `triage.sessionId.${patientId}` : ''
}

/** 清除当前患者的会话缓存；无患者身份时不动任何缓存 */
function clearSessionCache() {
  const cacheKey = sessionKey()
  if (cacheKey) localStorage.removeItem(cacheKey)
}
const DANGER_PATTERN = /危险信号|胸痛伴呼吸困难|剧烈头痛伴呕吐|发热伴惊厥|大出血|疑似中毒|自伤风险/

const router = useRouter()
const auth = useAuthStore()
const sessionId = ref('')
const draft = ref('')
const bubbles = ref<ChatBubble[]>([])
const sending = ref(false)
const waitingReply = ref(false)
const loadingHistory = ref(false)
const errorMsg = ref('')
const summary = ref<TriageSummaryDTO | null>(null)
const reportLoading = ref(false)
const scrollRef = ref()

let failedText: string | null = null

const hasDanger = computed(() => {
  if (!summary.value) return false
  return DANGER_PATTERN.test(summary.value.chiefComplaint)
    || summary.value.symptoms.some((symptom) => DANGER_PATTERN.test(symptom))
})

const adviceText = computed(() => {
  if (hasDanger.value) return '已发现需要优先处理的危险信号，请立即前往急诊或联系急救服务。'
  if (summary.value?.recommendedDepartmentId) {
    return '建议结合症状摘要选择推荐科室；科室建议用于分流参考，最终诊疗安排以线下医生评估为准。'
  }
  return '目前信息尚不完整，建议补充症状部位、持续时间及伴随表现后再查看科室建议。'
})

function symptomColor(symptom: string): 'success' | 'info' | 'warning' {
  if (/发热|疼痛|呕吐|出血/.test(symptom)) return 'warning'
  if (/情绪|焦虑|睡眠/.test(symptom)) return 'info'
  return 'success'
}

function isDangerTag(symptom: string): boolean {
  return DANGER_PATTERN.test(symptom)
}

function pushBubble(bubble: Omit<ChatBubble, 'id'>): ChatBubble {
  bubbles.value.push({
    ...bubble,
    id: `b-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
  })
  // 返回响应式代理而非原始对象：后续对 content/failed 的修改才能触发界面更新
  const proxy = bubbles.value[bubbles.value.length - 1]
  scrollBottom()
  return proxy
}

function scrollBottom() {
  nextTick(() => scrollRef.value?.setScrollTop(99999))
}

async function ensureSession(): Promise<string> {
  if (sessionId.value) return sessionId.value
  // 请求前记录患者身份：响应返回后校验，期间退出登录/切换账号则丢弃结果，
  // 防止旧请求返回覆盖新账号的会话缓存（组长 PR #15 审查意见 1）
  const requesterId = currentPatientId()
  const session = await createSession()
  if (currentPatientId() !== requesterId) {
    throw new Error('登录状态已变化，请重新操作')
  }
  sessionId.value = session.sessionId
  const cacheKey = sessionKey()
  if (cacheKey) localStorage.setItem(cacheKey, session.sessionId)
  return session.sessionId
}

async function newSession() {
  bubbles.value = []
  summary.value = null
  failedText = null
  errorMsg.value = ''
  sessionId.value = ''
  clearSessionCache()
  try {
    await ensureSession()
    pushBubble({ sender: 'ASSISTANT', content: '您好，我来陪您梳理情况。请先说说目前最主要的不适，以及大约从什么时候开始。' })
  } catch (error) {
    errorMsg.value = error instanceof Error ? error.message : '创建会话失败'
  }
}

/** 退出登录：清空登录态并重置当前会话缓存，避免其他账号恢复到本会话 */
async function logout() {
  try {
    await ElMessageBox.confirm('退出后将结束本次导诊，重新登录后可再次使用。', '退出登录', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning',
    })
  } catch {
    return // 用户取消
  }
  // 先按当前患者取会话缓存 key，再清登录态（登出后 patientId 已空，取不到正确 key）
  const sessionCacheKey = sessionKey()
  auth.logout()
  bubbles.value = []
  summary.value = null
  failedText = null
  errorMsg.value = ''
  sessionId.value = ''
  if (sessionCacheKey) localStorage.removeItem(sessionCacheKey)
  await router.replace('/login')
}

onMounted(async () => {
  const cacheKey = sessionKey()
  // 未登录/非患者身份：不读缓存，会话恢复交由全局认证逻辑处理（组长 PR #15 审查意见 2）
  if (!cacheKey) return

  const requesterId = currentPatientId()
  const saved = localStorage.getItem(cacheKey)
  if (!saved) return

  loadingHistory.value = true
  try {
    sessionId.value = saved
    const page = await listMessages(saved)
    // 恢复历史期间退出登录/切换账号：丢弃旧响应，不渲染也不清缓存，避免影响新账号
    if (currentPatientId() !== requesterId) return
    for (const message of page.records) {
      pushBubble({ sender: message.sender, content: message.content })
    }
    if (page.records.length === 0) {
      pushBubble({ sender: 'ASSISTANT', content: '已恢复上次会话。请继续补充症状，我会根据您的回答调整追问。' })
    }
  } catch {
    if (currentPatientId() !== requesterId) return
    clearSessionCache()
    sessionId.value = ''
    errorMsg.value = '无法恢复上次会话，请新建会话后继续。'
  } finally {
    loadingHistory.value = false
  }
})

async function sendText(text: string) {
  errorMsg.value = ''
  const mine = pushBubble({ sender: 'PATIENT', content: text })
  sending.value = true
  waitingReply.value = true

  try {
    const sid = await ensureSession()
    const reply = await sendMessage(sid, text)
    failedText = null
    waitingReply.value = false
    // 当前接口整段返回，以打字机模拟流式输出；接入 SSE 时在此替换为增量追加。
    await typeOut(reply.content)
  } catch (error) {
    waitingReply.value = false
    const status = httpStatus(error)
    if (status === 409) {
      // 联调后端约定：问诊信息采集完成后会话关闭，再发消息返回 409（见 docs/development/triage-local.md）。
      // 此时不需要重试，引导用户新建会话即可。
      pushBubble({
        sender: 'ASSISTANT',
        content: '本次问诊已经完成，信息已整理进导诊报告。如需新的问诊，请点击右上角「新建会话」。',
      })
      errorMsg.value = ''
    } else {
      mine.failed = true
      failedText = text
      errorMsg.value = error instanceof Error ? error.message : '发送失败，请重试'
    }
  } finally {
    sending.value = false
  }
}

function sendDraft() {
  const text = draft.value.trim()
  if (!text || sending.value) return
  draft.value = ''
  void sendText(text)
}

function sendQuick(question: string) {
  if (!sending.value) void sendText(question)
}

async function retryFailed(bubble: ChatBubble) {
  if (!failedText || sending.value) return
  const text = failedText
  failedText = null
  bubbles.value = bubbles.value.filter((item) => item.id !== bubble.id)
  await sendText(text)
}

async function typeOut(fullText: string) {
  const bubble = pushBubble({ sender: 'ASSISTANT', content: '', typing: true })
  for (const character of fullText) {
    bubble.content += character
    await new Promise((resolve) => setTimeout(resolve, 22))
    scrollBottom()
  }
  bubble.typing = false
}

async function makeReport() {
  if (!sessionId.value) return
  // 请求前记录患者与会话：响应返回后校验，期间新建会话/退出登录/切换账号则丢弃旧结果，
  // 异常分支也不得清除新会话的缓存（组长 PR #15 审查补充意见）
  const requesterId = currentPatientId()
  const requestSessionId = sessionId.value
  reportLoading.value = true
  errorMsg.value = ''
  try {
    const result = await getSummary(requestSessionId)
    if (currentPatientId() !== requesterId || sessionId.value !== requestSessionId) return
    summary.value = result
  } catch (error) {
    // 患者或会话已变化：旧请求的任何结果（含错误提示）都不得影响当前会话
    if (currentPatientId() !== requesterId || sessionId.value !== requestSessionId) return
    const status = httpStatus(error)
    if (status === 422) {
      // 联调后端约定：症状信息不足时摘要接口返回 422，提示继续对话而非报错。
      errorMsg.value = 'AI 还在收集你的症状信息，请再聊几轮（描述症状、持续时间、伴随情况）后再生成报告。'
    } else if (status === 404) {
      errorMsg.value = '会话不存在或已过期（联调后端重启会清空数据），请点击「新建会话」重新开始。'
      // 走到这里说明患者与会话均未变化，清的是同一个会话的缓存，安全
      sessionId.value = ''
      clearSessionCache()
    } else {
      errorMsg.value = error instanceof Error ? error.message : '生成报告失败'
    }
  } finally {
    reportLoading.value = false
  }
}

/** 提取 axios 错误的 HTTP 状态码；非请求错误返回 undefined */
function httpStatus(error: unknown): number | undefined {
  return (error as { response?: { status?: number } } | null)?.response?.status
}

function goBooking() {
  if (!sessionId.value || hasDanger.value) return
  void router.push({ path: '/triage/booking', query: { sessionId: sessionId.value } })
}

function onHelp() {
  void ElMessageBox.alert(
    '如症状严重或突然加重，请及时前往急诊或联系急救服务。普通咨询可联系导诊台工作人员。',
    '求助说明',
    { confirmButtonText: '知道了' },
  )
}
</script>

<style scoped>
.triage-page {
  --med-primary: #137c72;
  --med-primary-dark: #0f635d;
  --med-ink: #183b4b;
  --med-muted: #718793;
  --med-line: #e2eceb;
  --med-soft: #f2f8f7;
  --med-card-radius: 18px;
  --med-bubble-radius: 16px;
  max-width: 54rem;
  margin: 0 auto;
  padding: 1.5rem;
  display: flex;
  flex-direction: column;
  gap: 1rem;
  color: var(--med-ink);
}
.page-header, .header-actions, .chat-card-heading, .report-heading, .input-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: .8rem;
}
.eyebrow { color: var(--med-primary); font-size: .76rem; font-weight: 700; letter-spacing: .08em; }
.page-header h2 { margin: .25rem 0; font-size: 1.55rem; }
.sub, .muted { color: var(--med-muted); }
.sub { margin: 0; font-size: .9rem; }
.alert-card, .chat-card, .input-card, .report-card { border-radius: var(--med-card-radius); }
.chat-card, .report-card { border: 1px solid var(--med-line); }
.chat-card-heading { justify-content: flex-start; padding-bottom: .8rem; border-bottom: 1px solid var(--med-line); }
.chat-card-heading > div:nth-child(2), .report-heading > div:nth-child(2) { display: flex; flex-direction: column; gap: .2rem; }
.chat-card-heading .muted, .report-heading span { font-size: .78rem; }
.section-icon, .report-icon { width: 2.35rem; height: 2.35rem; display: grid; place-items: center; border-radius: 12px; background: var(--med-soft); color: var(--med-primary); font-weight: 800; }
.session-pill { margin-left: auto; padding: .25rem .65rem; border-radius: 999px; background: var(--med-soft); color: var(--med-primary); font-size: .75rem; }
.chat-scroll { padding: .7rem .2rem; }
.chat-empty { min-height: 370px; display: flex; flex-direction: column; justify-content: center; align-items: center; color: var(--med-muted); }
.chat-empty p { margin: .35rem 0; font-size: .88rem; }
.empty-icon { width: 3rem; height: 3rem; display: grid; place-items: center; margin-bottom: .8rem; border-radius: 50%; color: var(--med-primary); background: var(--med-soft); font-size: 1.5rem; }
.chat-row { display: flex; align-items: flex-end; gap: .55rem; margin: .9rem .3rem; }
.row-left { justify-content: flex-start; }
.row-right { justify-content: flex-end; }
.avatar { flex: 0 0 2rem; width: 2rem; height: 2rem; display: grid; place-items: center; border-radius: 50%; font-size: .75rem; font-weight: 700; }
.avatar-ai { color: var(--med-primary-dark); background: #e4f2ef; }
.avatar-user { color: #526778; background: #edf1f5; }
.message-column { max-width: min(78%, 38rem); }
.message-meta { margin: 0 .2rem .25rem; color: var(--med-muted); font-size: .72rem; }
.row-right .message-meta { text-align: right; }
.bubble { padding: .7rem .9rem; border-radius: var(--med-bubble-radius); line-height: 1.7; font-size: .92rem; white-space: pre-wrap; }
.bubble-ai { color: var(--med-ink); background: #f3f8f7; border: 1px solid var(--med-line); border-bottom-left-radius: 5px; }
.bubble-user { color: white; background: var(--med-primary); border-bottom-right-radius: 5px; }
.cursor { animation: blink 1s steps(1) infinite; }
@keyframes blink { 50% { opacity: 0; } }
.retry-btn { margin-top: .4rem; }
.thinking { display: flex; gap: .25rem; min-width: 3.5rem; justify-content: center; }
.thinking span { width: .35rem; height: .35rem; border-radius: 50%; background: #8aa9a3; animation: pulse 1s infinite alternate; }
.thinking span:nth-child(2) { animation-delay: .2s; }
.thinking span:nth-child(3) { animation-delay: .4s; }
@keyframes pulse { to { opacity: .25; transform: translateY(-3px); } }
.quick-block { padding-top: .8rem; border-top: 1px solid var(--med-line); }
.quick-label { color: var(--med-muted); font-size: .75rem; }
.quick-row { display: flex; flex-wrap: wrap; gap: .45rem; margin-top: .5rem; }
.quick-tag { cursor: pointer; border-radius: 999px; }
.input-card { padding: .8rem; border: 1px solid var(--med-line); background: white; box-shadow: 0 5px 18px #193f4d0a; }
.input-actions { margin-top: .55rem; display: flex; align-items: center; justify-content: space-between; gap: .8rem; }
.input-buttons { display: flex; align-items: center; gap: .8rem; }
.input-note, .disclaimer { color: var(--med-muted); font-size: .74rem; }
.report-heading { justify-content: flex-start; }
.danger-alert { margin-bottom: 1rem; }
.report-item { display: grid; grid-template-columns: 6rem 1fr; gap: .8rem; padding: .8rem 0; border-bottom: 1px solid var(--med-line); }
.report-label { color: var(--med-muted); font-size: .84rem; }
.report-value { line-height: 1.6; }
.symptom-tags { display: flex; flex-wrap: wrap; gap: .4rem; }
.advice-note { margin: 1rem 0; padding: .9rem 1rem; border-radius: 12px; background: var(--med-soft); }
.advice-note b { color: var(--med-primary-dark); }
.advice-note p { margin: .4rem 0; line-height: 1.6; }
.advice-note small { color: var(--med-muted); line-height: 1.5; }
.disclaimer { text-align: center; margin: 0; }
.help-link { margin-left: .25rem; color: var(--med-primary); }
@media (max-width: 640px) {
  .triage-page { padding: 1rem; }
  .page-header { align-items: flex-start; flex-direction: column; }
  .header-actions { width: 100%; justify-content: flex-start; }
  .message-column { max-width: 84%; }
  .report-item { grid-template-columns: 4.5rem 1fr; }
}
</style>
