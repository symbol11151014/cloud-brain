<template>
  <div class="assistant-extras">
    <!-- 模型降级提示：后端大模型不可用时的离线问答，明确告知患者结果仅供参考（前端只读展示，不改契约） -->
    <div v-if="parsed.degraded" class="degraded-tag">⚡ 当前为离线规则问答，结果仅供参考</div>

    <!-- 排班候选：快捷选择按钮（点击即发送对应文本，仍由患者主动触发） -->
    <div v-if="parsed.kind === 'schedule-options' && interactive" class="action-row">
      <el-button
        v-for="option in parsed.options"
        :key="option.index"
        size="small"
        type="primary"
        plain
        class="action-btn"
        @click="emit('send', `第${option.index}个`)"
      >
        选第 {{ option.index }} 个 · {{ option.period }} {{ option.doctor }}
      </el-button>
    </div>

    <!-- 待确认：核对信息 + 确认/放弃按钮 -->
    <div v-else-if="parsed.kind === 'confirm-pending'" class="confirm-card">
      <div class="confirm-head">请核对本次挂号</div>
      <div class="confirm-body">{{ parsed.bookingLabel }}</div>
      <div v-if="interactive" class="action-row">
        <el-button size="small" type="primary" class="action-btn" @click="emit('send', '确认挂号')">
          确认挂号
        </el-button>
        <el-button size="small" plain class="action-btn" @click="emit('send', '放弃本次选择')">
          放弃本次选择
        </el-button>
      </div>
      <div v-else class="confirm-note">请回复「确认挂号」或「放弃本次选择」继续操作。</div>
    </div>

    <!-- 挂号成功回执卡片 -->
    <div v-else-if="parsed.kind === 'booking-success'" class="receipt-card">
      <div class="receipt-head">
        <span class="receipt-check">✔</span>
        挂号成功
      </div>
      <div class="receipt-body">{{ parsed.bookingLabel }}</div>
      <div class="receipt-ids">
        <span class="receipt-id">挂号编号 <b>{{ parsed.registrationId }}</b></span>
        <span class="receipt-id">就诊编号 <b>{{ parsed.encounterId }}</b></span>
      </div>
      <div class="receipt-note">号源已扣减，请按时就诊；就诊时出示就诊编号即可。</div>
      <div v-if="parsed.encounterId" class="receipt-actions">
        <el-button size="small" type="primary" plain @click="goVisitDetail">查看挂号详情</el-button>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { parseAssistantReply } from '../utils/replyParser'
import { USE_MOCK_BOOKING } from '../api/triage'

const router = useRouter()

// interactive：仅最新一条助手消息可点击快捷按钮，历史消息只读展示
const props = defineProps<{
  content: string
  interactive: boolean
}>()

const emit = defineEmits<{ send: [text: string] }>()

const parsed = computed(() => parseAssistantReply(props.content))

// 挂号成功卡片：凭返回的 encounterId 跳转就诊详情（患者端「我的就诊」详情页）；
// 演示模式的挂号不写入真实就诊系统（前端模拟编号），真实详情页必然查不到，
// 此时提示以回执为准，真实模式不受影响照常跳转
function goVisitDetail() {
  if (!parsed.value.encounterId) return
  if (USE_MOCK_BOOKING) {
    ElMessage.info('演示模式：挂号记录未写入真实就诊系统，详情以挂号成功回执为准。')
    return
  }
  void router.push(`/patient/visits/${parsed.value.encounterId}`)
}
</script>

<style scoped>
.assistant-extras {
  margin-top: 6px;
}

.action-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.action-btn {
  border-radius: 14px;
}

.degraded-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 2px 8px;
  border-radius: 999px;
  border: 1px solid var(--el-color-warning-light-5);
  background: var(--el-color-warning-light-9);
  color: var(--el-color-warning-dark-2);
  font-size: 12px;
  margin-bottom: 4px;
}

.confirm-card,
.receipt-card {
  border: 1px solid var(--el-border-color-light);
  border-radius: 10px;
  padding: 10px 12px;
  background: var(--el-fill-color-lighter);
  max-width: 340px;
}

.confirm-head,
.receipt-head {
  font-weight: 600;
  font-size: 13px;
  margin-bottom: 4px;
  color: var(--el-text-color-primary);
}

.receipt-head {
  color: var(--el-color-success);
  display: flex;
  align-items: center;
  gap: 6px;
}

.receipt-check {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: var(--el-color-success);
  color: #fff;
  font-size: 11px;
}

.confirm-body,
.receipt-body {
  font-size: 13px;
  line-height: 1.5;
  color: var(--el-text-color-regular);
}

.confirm-note {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.receipt-ids {
  margin-top: 8px;
  display: flex;
  gap: 14px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.receipt-id b {
  color: var(--el-color-primary);
  font-size: 14px;
  margin-left: 2px;
}

.receipt-note {
  margin-top: 6px;
  font-size: 12px;
  color: var(--el-text-color-secondary);
}

.receipt-actions {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
}
</style>
