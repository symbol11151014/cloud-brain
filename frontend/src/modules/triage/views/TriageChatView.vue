<template>
  <div class="triage-page">
    <PageHeader title="AI 智能导诊" :user-name="`患者 ${auth.user?.patientId ?? '—'}`">
      <template #actions>
        <el-button :disabled="sending" @click="newSession">新建会话</el-button>
        <el-button type="danger" plain :disabled="sending" @click="logout">退出登录</el-button>
      </template>
    </PageHeader>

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
        <div v-if="loadingHistory" class="chat-loading">
          <span class="loading-dot"></span>
          正在恢复上次会话…
        </div>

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
            <!-- 自然语言挂号协议的结构化附加区：快捷选择/确认按钮/成功回执（Z09） -->
            <AssistantActions
              v-if="bubble.sender === 'ASSISTANT' && !bubble.typing"
              :content="bubble.content"
              :interactive="canAct(bubble)"
              @send="sendText"
            />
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
        <ul>
          <li>就诊前整理近期用药、既往病史及过敏情况，携带有效证件按预约时间到院报到。</li>
          <li>如症状持续加重、出现新的不适或未按预期缓解，请及时就诊并遵医嘱复诊。</li>
          <li>科室建议仅作就诊分流参考，具体诊疗方案以医生当面评估为准。</li>
        </ul>
      </div>
      <el-button type="primary" :disabled="hasDanger" @click="goBooking">
        {{ hasDanger
          ? '请优先急诊就医'
          : (bookedInSession ? '已挂号 · 查看就诊详情' : '查看推荐并挂号') }}
      </el-button>
    </el-card>

    <p class="disclaimer">本页面为辅助分诊信息，不构成诊断或治疗建议；紧急情况请立即寻求线下急救。</p>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createSession, getSummary, listMessages, sendMessage, USE_MOCK_BOOKING } from '../api/triage'
import { buildVerifiedReceipt } from '../utils/registrationReceipt'
import { apiMessage, isNetworkError } from '../utils/apiError'
import { parseAssistantReply } from '../utils/replyParser'
import AssistantActions from '../components/AssistantActions.vue'
// 全局唯一登录态（PR #8 base 模块），导诊页面只读患者身份，不自带登录实现
import { useAuthStore } from '../../base/stores/auth'
import PageHeader from '../../base/components/PageHeader.vue'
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

// 导诊摘要/挂号回执缓存按「患者 + 会话」双重隔离：key 含 patientId，
// 切换账号或登出后读不到其他患者的缓存，避免旧数据串用（组长 PR #34 审查意见 4）
function summaryCacheKey(sessionId: string): string {
  return `triage-summary-${currentPatientId()}-${sessionId}`
}
function receiptCacheKey(sessionId: string): string {
  return `triage-receipt-${currentPatientId()}-${sessionId}`
}
/** 清理当前患者的全部摘要/回执缓存；登出或切换账号前调用（须在登录态清除前，否则取不到 patientId） */
function clearPatientArtifacts() {
  const patientId = currentPatientId()
  if (!patientId) return
  const prefixes = [`triage-summary-${patientId}-`, `triage-receipt-${patientId}-`]
  const doomed: string[] = []
  for (let i = 0; i < localStorage.length; i++) {
    const k = localStorage.key(i)
    if (k && prefixes.some((p) => k.startsWith(p))) doomed.push(k)
  }
  doomed.forEach((k) => localStorage.removeItem(k))
}
const DANGER_PATTERN = /危险信号|胸痛伴呼吸困难|剧烈头痛伴呕吐|发热伴惊厥|大出血|疑似中毒|自伤风险/

const router = useRouter()
const route = useRoute()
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

const hasDanger = computed(() => {
  if (!summary.value) return false
  return DANGER_PATTERN.test(summary.value.chiefComplaint)
    || summary.value.symptoms.some((symptom) => DANGER_PATTERN.test(symptom))
})

// 本次会话是否已挂号成功（解析聊天气泡中的挂号回执），用于避免报告页误导患者重复预约；
// 仅解析助手消息：患者自己输入的文字不参与回执识别，防止把患者输入误判为挂号成功（组长 PR #34 审查意见 3）
const bookedInSession = computed(() =>
  bubbles.value.some((bubble) =>
    bubble.sender === 'ASSISTANT' && parseAssistantReply(bubble.content).kind === 'booking-success'),
)

// 最近一次挂号成功对应的就诊编号：报告页「已挂号」状态下跳就诊详情用（同样仅认助手消息）
const latestEncounterId = computed(() => {
  for (let i = bubbles.value.length - 1; i >= 0; i--) {
    if (bubbles.value[i].sender !== 'ASSISTANT') continue
    const parsed = parseAssistantReply(bubbles.value[i].content)
    if (parsed.kind === 'booking-success' && parsed.encounterId) return parsed.encounterId
  }
  return ''
})

const adviceText = computed(() => {
  if (hasDanger.value) return '已发现需要优先处理的危险信号，请立即前往急诊或联系急救服务。'
  // 沿用 #35 的摘要提示修复：不再提示「信息不完整」，仅按摘要是否关联推荐科室区分文案
  if (summary.value?.recommendedDepartmentId) {
    return '建议结合症状摘要选择推荐科室；科室建议用于分流参考，最终诊疗安排以线下医生评估为准。'
  }
  return '暂未关联推荐科室，可查看最新推荐或手动选择科室。'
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
  // 请求前记录患者身份：响应返回后校验，期间退出登录/切换账号则丢弃结果（组长 PR #15 审查意见 1）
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
  errorMsg.value = ''
  sessionId.value = ''
  clearSessionCache()
  try {
    await ensureSession()
    pushBubble({ sender: 'ASSISTANT', content: '您好，我来陪您梳理情况。请先说说目前最主要的不适，以及大约从什么时候开始。' })
  } catch (error) {
    errorMsg.value = apiMessage(error) || '创建会话失败，请稍后重试'
  }
}

/** 退出登录：清空登录态并重置当前会话缓存，避免其他账号恢复到本会话 */
async function logout() {
  try {
    await ElMessageBox.confirm('退出后将结束本次导诊，重新登录后可再次使用。', '退出登录', {
      confirmButtonText: '退出', cancelButtonText: '取消', type: 'warning',
    })
  } catch {
    return // 用户取消
  }
  // 先按当前患者取会话缓存 key 并清理该患者的摘要/回执缓存，再清登录态
  //（登出后 patientId 已空，取不到正确的 key）
  const sessionCacheKey = sessionKey()
  clearPatientArtifacts()
  auth.logout()
  bubbles.value = []
  summary.value = null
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
  // 无历史会话缓存时不提前返回：下方摘要/回执恢复与挂号回跳核验仍需执行（组长 PR #34 审查意见 5）
  if (saved) {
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
  }

  // 摘要按会话本地持久化：刷新/返回后恢复报告卡（历史消息接口不提供摘要）；
  // 服务端数据为准——本地缓存仅在刚由服务端返回时写入
  try {
    const savedSummary = localStorage.getItem(summaryCacheKey(sessionId.value))
    if (savedSummary) summary.value = JSON.parse(savedSummary) as TriageSummaryDTO
  } catch { /* 解析失败或不可用时跳过，报告卡保持隐藏 */ }

  // 挂号成功卡片恢复（按「患者+会话」持久化在 localStorage）：
  // 本地只存挂号编号，恢复时必须重新调后端核验挂号记录归属并以后端数据
  // 重建回执文本，localStorage 中的文本不作为挂号成功依据（组长审查意见）；
  // 服务端已有相同回执时跳过，防止重复插入
  try {
    const savedReceipt = localStorage.getItem(receiptCacheKey(sessionId.value))
    if (savedReceipt) {
      const parsed = JSON.parse(savedReceipt) as { registrationId?: string; detail?: string }
      const regId = String(parsed.registrationId ?? '')
      if (/^[1-9][0-9]*$/.test(regId)) {
        // 核验必须通过才展示；detail 仅作展示兜底（演示模式页面刷新后 mock 排班数据
        // 会重建，真实模式以后端重建结果为准），成功状态仍完全以后端核验为准
        const receiptSessionAtRequest = sessionId.value
        const receipt = await buildVerifiedReceipt(regId, currentPatientId(), undefined, String(parsed.detail ?? ''))
        // 异步核验期间退出登录/切换账号/切换会话则放弃插入，避免跨账号或把旧回执插入新会话
        if (
          receipt &&
          currentPatientId() === requesterId &&
          sessionId.value === receiptSessionAtRequest &&
          !bubbles.value.some((b) => b.sender === 'ASSISTANT' && b.content === receipt.text)
        ) {
          pushBubble({ sender: 'ASSISTANT', content: receipt.text })
        }
      }
    }
  } catch { /* 解析失败或接口不可用时跳过恢复，不展示不可信的挂号成功卡片 */ }

  // 挂号页挂号成功后带编号回跳：回执不能仅凭 URL 参数生成——
  // 科室/医生/日期等展示信息全部调后端接口核验后重建（组长审查意见：
  // 展示数据以后端为准，URL 的 label 等参数不参与回执内容）；
  // 核实通过才插入挂号成功卡片并持久化；随后清掉 query 防止刷新重复核验
  const bookedReg = String(route.query.registrationId ?? '')
  const bookedEnc = String(route.query.encounterId ?? '')
  if (route.query.booked === '1' && /^[1-9][0-9]*$/.test(bookedReg) && /^[1-9][0-9]*$/.test(bookedEnc)) {
    // 会话绑定（组长审查意见：避免同一患者不同导诊会话之间错误关联挂号回执）：
    // 正常回跳必带挂号发起时的 sessionId（聊天页跳挂号页时固定携带）。
    // 先记录核验前的患者与会话快照；异步核验返回后复核两者未变化才继续，
    // 且仅当 URL 会话与当前会话一致时才写缓存并插入卡片——一致性校验前置，
    // 指向其他会话、缺失或非法 sessionId 的回跳一律不插入、不落缓存
    const originSession = String(route.query.sessionId ?? '').trim()
    const originValid = /^[a-zA-Z0-9_-]{1,64}$/.test(originSession)
    const requesterId = currentPatientId()
    const sessionAtRequest = sessionId.value
    const verifiedReceipt = await buildVerifiedReceipt(bookedReg, currentPatientId(), bookedEnc)
    const identityChanged = currentPatientId() !== requesterId || sessionId.value !== sessionAtRequest
    if (!identityChanged && verifiedReceipt && originValid && originSession === sessionId.value) {
      try {
        localStorage.setItem(
          receiptCacheKey(sessionId.value),
          JSON.stringify({ registrationId: bookedReg, detail: verifiedReceipt.detail }),
        )
      } catch { /* 忽略 */ }
      if (!bubbles.value.some((b) => b.sender === 'ASSISTANT' && b.content === verifiedReceipt.text)) {
        pushBubble({ sender: 'ASSISTANT', content: verifiedReceipt.text })
      }
    } else if (!identityChanged && !verifiedReceipt) {
      errorMsg.value = '未能核实挂号记录，请前往「我的就诊」确认挂号状态。'
    }
    // 其余情况（核验期间身份/会话变化、verifiedReceipt 存在但会话不一致）：
    // 不插入、不落缓存，静默清参数
    await nextTick()
    void router.replace({ path: '/triage/chat' })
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
    waitingReply.value = false
    // 当前接口整段返回，以打字机模拟流式输出；接入 SSE 时在此替换为增量追加。
    await typeOut(reply.content)
  } catch (error) {
    waitingReply.value = false
    const status = httpStatus(error)
    if (status === 409) {
      const detail = apiMessage(error)
      pushBubble({
        sender: 'ASSISTANT',
        content: detail.includes('已更新')
          ? '会话已在其他页面更新，请刷新页面后继续。'
          : detail || '操作冲突，请刷新记录后核对。',
      })
      errorMsg.value = ''
    } else {
      // 失败原文记在气泡上：多条消息同时失败时各自重试互不干扰
      mine.failed = true
      mine.failedText = text
      errorMsg.value = isNetworkError(error)
        ? '网络连接异常，请检查网络后重试'
        : apiMessage(error) || '发送失败，请稍后重试'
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

/** 仅最后一条助手消息展示可点的快捷按钮；发送中禁用（打字中由模板 v-if 排除） */
function canAct(bubble: ChatBubble): boolean {
  return bubble.id === bubbles.value[bubbles.value.length - 1]?.id && !sending.value
}

async function retryFailed(bubble: ChatBubble) {
  if (!bubble.failedText || sending.value) return
  const text = bubble.failedText
  bubbles.value = bubbles.value.filter((item) => item.id !== bubble.id)
  await sendText(text)
}

async function typeOut(fullText: string) {
  const bubble = pushBubble({ sender: 'ASSISTANT', content: '', typing: true })
  // 打字速度按总时长自适应：上限约 6 秒放完，长回复不拖沓，短回复保留打字感
  const step = Math.max(4, Math.min(22, 6000 / Math.max(fullText.length, 1)))
  for (const character of fullText) {
    bubble.content += character
    await new Promise((resolve) => setTimeout(resolve, step))
    scrollBottom()
  }
  bubble.typing = false
  // 打字完成后快捷按钮/回执卡片才出现，补一次滚动保证附加区可见
  scrollBottom()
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
    // 摘要按「患者+会话」本地持久化：刷新/返回后报告卡仍在，问题⑤的「已挂号」按钮状态才能完整生效
    try {
      localStorage.setItem(summaryCacheKey(requestSessionId), JSON.stringify(result))
    } catch { /* localStorage 不可用时跳过 */ }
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
      errorMsg.value = apiMessage(error) || '生成报告失败，请稍后重试'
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
  // 本次会话已挂号成功：不再引导重复预约，改为跳转就诊详情
  if (bookedInSession.value && latestEncounterId.value) {
    // 演示模式的挂号不写入真实就诊系统（前端模拟编号），真实详情页必然查不到；
    // 此时以挂号成功回执为准并提示，真实模式不受影响照常跳转
    if (USE_MOCK_BOOKING) {
      ElMessage.info('演示模式：挂号记录未写入真实就诊系统，详情以挂号成功回执为准。')
      return
    }
    void router.push(`/patient/visits/${latestEncounterId.value}`)
    return
  }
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

<style scoped src="../../base/views/workspace.css"></style>
<style scoped src="../styles/triage-chat.css"></style>
