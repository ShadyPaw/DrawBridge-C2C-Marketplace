<template>
  <el-dialog
    v-model="dialogVisible"
    title="AI 客服"
    width="560px"
    destroy-on-close
    @opened="scrollToBottom"
    @closed="handleClosed"
  >
    <div class="ai-service-shell">
      <section class="ai-service-hero">
        <div class="ai-service-hero__title">订单、退款、物流、风控结果都可以问</div>
        <div class="ai-service-hero__text">
          我会优先按平台真实状态解释，再调用云端 AI 把回答整理得更自然。
        </div>
        <div v-if="resolvedOrderId" class="ai-service-context">
          已自动关联当前订单：#{{ resolvedOrderId }}
        </div>
      </section>

      <section ref="messageListRef" class="ai-service-messages">
        <article
          v-for="(item, index) in messages"
          :key="`${item.role}-${index}`"
          class="ai-message"
          :class="`ai-message--${item.role}`"
        >
          <div class="ai-message__bubble">
            <div class="ai-message__content">{{ item.content }}</div>

            <div v-if="statusEntries(item.relatedStatus).length" class="ai-status-card">
              <div
                v-for="entry in statusEntries(item.relatedStatus)"
                :key="entry.label"
                class="ai-status-card__item"
              >
                <span>{{ entry.label }}</span>
                <strong>{{ entry.value }}</strong>
              </div>
            </div>

            <div v-if="item.suggestions?.length" class="ai-suggestions">
              <span
                v-for="suggestion in item.suggestions"
                :key="suggestion"
                class="ai-suggestion-pill"
              >
                {{ suggestion }}
              </span>
            </div>
          </div>
        </article>

        <div v-if="messages.length === 1" class="ai-example-row">
          <button type="button" class="ai-example-chip" @click="fillExample('为什么不能取消订单？')">
            为什么不能取消订单？
          </button>
          <button type="button" class="ai-example-chip" @click="fillExample('退款中是什么意思？')">
            退款中是什么意思？
          </button>
          <button type="button" class="ai-example-chip" @click="fillExample('为什么看不到完整物流？')">
            为什么看不到完整物流？
          </button>
        </div>
      </section>

      <section class="ai-service-editor">
        <div class="ai-service-editor__row">
          <span class="ai-service-editor__label">订单号</span>
          <el-input
            v-model="orderIdInput"
            placeholder="可选，填写后会结合真实订单状态解释"
            clearable
          />
        </div>

        <el-input
          v-model="inputText"
          type="textarea"
          :rows="3"
          resize="none"
          placeholder="输入你想咨询的问题，例如：为什么不能取消订单？"
          @keydown.enter.exact.prevent="sendMessage"
        />

        <div class="ai-service-editor__footer">
          <span class="ai-service-editor__tip">只做解释和引导，不会直接改订单、退款或物流状态。</span>
          <el-button type="primary" :loading="sending" :disabled="!canSend" @click="sendMessage">
            发送
          </el-button>
        </div>
      </section>
    </div>
  </el-dialog>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { aiCustomerServiceApi } from '../api'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  },
  orderId: {
    type: [Number, String],
    default: null
  },
  scene: {
    type: String,
    default: ''
  }
})

const emit = defineEmits(['update:modelValue'])

const inputText = ref('')
const sending = ref(false)
const messageListRef = ref(null)
const orderIdInput = ref(props.orderId ? String(props.orderId) : '')
const messages = ref([createWelcomeMessage(props.orderId)])

const dialogVisible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const resolvedOrderId = computed(() => {
  const rawValue = `${orderIdInput.value || props.orderId || ''}`.trim()
  if (!rawValue) return null
  const numericValue = Number(rawValue)
  return Number.isFinite(numericValue) && numericValue > 0 ? numericValue : null
})

const canSend = computed(() => Boolean(inputText.value.trim()) && !sending.value)

watch(() => props.orderId, (value) => {
  orderIdInput.value = value ? String(value) : ''
})

function createWelcomeMessage(orderId) {
  const content = orderId
    ? `你好，我可以结合订单 #${orderId} 的真实状态，解释订单、退款、物流和风控结果。`
    : '你好，我可以帮你解释订单状态、退款规则、物流状态和风控结果。'

  return {
    role: 'assistant',
    content,
    suggestions: ['可直接提问', '可选填写订单号', '回复只做解释和引导'],
    relatedStatus: orderId ? { orderId } : null
  }
}

function fillExample(text) {
  inputText.value = text
}

async function sendMessage() {
  const message = inputText.value.trim()
  if (!message) return

  const currentOrderId = resolvedOrderId.value
  messages.value.push({ role: 'user', content: message })
  inputText.value = ''
  sending.value = true
  scrollToBottom()

  try {
    const response = await aiCustomerServiceApi.chat({
      message,
      orderId: currentOrderId,
      scene: props.scene || undefined
    })

    messages.value.push({
      role: 'assistant',
      content: response.data?.answer || '暂时没有拿到客服回复，请稍后重试。',
      suggestions: response.data?.suggestions || [],
      relatedStatus: response.data?.relatedStatus || null
    })
    scrollToBottom()
  } catch (error) {
    console.error(error)
    ElMessage.error(error.response?.data?.message || error.message || 'AI 客服请求失败')
  } finally {
    sending.value = false
  }
}

function statusEntries(status) {
  if (!status) return []
  const entries = []
  const keyMap = [
    ['orderNo', '订单号'],
    ['orderStatusText', '订单状态'],
    ['refundStatusText', '退款状态'],
    ['logisticsStatusText', '物流状态'],
    ['riskAction', '风控动作'],
    ['riskReasonText', '风控说明']
  ]
  keyMap.forEach(([key, label]) => {
    if (status[key]) {
      entries.push({ label, value: status[key] })
    }
  })
  return entries
}

function scrollToBottom() {
  nextTick(() => {
    if (messageListRef.value) {
      messageListRef.value.scrollTop = messageListRef.value.scrollHeight
    }
  })
}

function handleClosed() {
  inputText.value = ''
  orderIdInput.value = props.orderId ? String(props.orderId) : ''
  messages.value = [createWelcomeMessage(props.orderId)]
}
</script>

<style scoped>
.ai-service-shell {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.ai-service-hero {
  padding: 18px;
  border-radius: 18px;
  background: linear-gradient(135deg, #fff7ed 0%, #fffdf8 100%);
  border: 1px solid #fed7aa;
}

.ai-service-hero__title {
  font-size: 18px;
  font-weight: 700;
  color: #9a3412;
}

.ai-service-hero__text {
  margin-top: 8px;
  color: #9a3412;
  line-height: 1.7;
}

.ai-service-context {
  margin-top: 12px;
  display: inline-flex;
  padding: 8px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.88);
  color: #7c2d12;
  font-size: 12px;
  font-weight: 600;
}

.ai-service-messages {
  max-height: 360px;
  overflow-y: auto;
  padding-right: 4px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ai-message {
  display: flex;
}

.ai-message--assistant {
  justify-content: flex-start;
}

.ai-message--user {
  justify-content: flex-end;
}

.ai-message__bubble {
  max-width: 88%;
  padding: 14px 16px;
  border-radius: 18px;
  background: #ffffff;
  border: 1px solid rgba(15, 23, 42, 0.08);
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.05);
}

.ai-message--user .ai-message__bubble {
  background: #1f2937;
  border-color: #1f2937;
  color: #fff;
}

.ai-message__content {
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
}

.ai-status-card {
  margin-top: 12px;
  display: grid;
  gap: 10px;
}

.ai-status-card__item {
  padding: 10px 12px;
  border-radius: 14px;
  background: #f8fafc;
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.ai-status-card__item span {
  font-size: 12px;
  color: #64748b;
}

.ai-status-card__item strong {
  color: #0f172a;
  font-size: 13px;
  line-height: 1.6;
  text-align: right;
}

.ai-suggestions {
  margin-top: 12px;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.ai-suggestion-pill {
  padding: 6px 10px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1d4ed8;
  font-size: 12px;
}

.ai-example-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.ai-example-chip {
  border: 0;
  border-radius: 999px;
  padding: 8px 12px;
  background: #f8fafc;
  color: #334155;
  cursor: pointer;
  transition: background-color 0.2s ease, transform 0.2s ease;
}

.ai-example-chip:hover {
  background: #eff6ff;
  transform: translateY(-1px);
}

.ai-service-editor {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ai-service-editor__row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.ai-service-editor__label {
  width: 48px;
  flex-shrink: 0;
  color: #64748b;
  font-size: 13px;
}

.ai-service-editor__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ai-service-editor__tip {
  color: #64748b;
  font-size: 12px;
  line-height: 1.6;
}

@media (max-width: 768px) {
  .ai-message__bubble {
    max-width: 100%;
  }

  .ai-service-editor__footer,
  .ai-service-editor__row {
    flex-direction: column;
    align-items: stretch;
  }

  .ai-service-editor__label {
    width: auto;
  }
}
</style>
