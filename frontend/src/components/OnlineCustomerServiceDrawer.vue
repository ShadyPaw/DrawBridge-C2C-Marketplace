<template>
  <el-drawer
    v-model="drawerVisible"
    direction="rtl"
    size="460px"
    :with-header="false"
    destroy-on-close
    append-to-body
    custom-class="online-customer-service-drawer"
    @opened="handleOpened"
    @closed="handleClosed"
  >
    <section class="service-drawer">
      <header class="service-drawer__header">
        <div>
          <h3>{{ text.title }}</h3>
          <p>{{ text.greeting }}</p>
        </div>
        <button type="button" class="service-drawer__close" @click="drawerVisible = false">
          <el-icon><Close /></el-icon>
        </button>
      </header>

      <div v-if="selectedOrder" class="service-order-banner">
        <span class="service-order-banner__label">{{ text.currentOrderLabel }}</span>
        <span class="service-order-banner__value">
          {{ selectedOrder.productTitle || text.defaultOrderTitle }} / {{ orderStatusText(selectedOrder.orderStatus) }}
        </span>
        <button type="button" class="service-order-banner__action" @click="openOrderPicker">
          {{ text.changeOrder }}
        </button>
      </div>

      <div class="service-drawer__body">
        <section ref="messageListRef" class="service-chat">
          <div v-if="messages.length === 0" class="service-welcome">
            <div class="service-welcome__copy">{{ text.greeting }}</div>
            <div class="service-welcome__actions">
              <button
                v-for="action in quickActions"
                :key="action.value"
                type="button"
                class="service-welcome__action"
                @click="sendPresetQuestion(action.value)"
              >
                {{ action.label }}
              </button>
            </div>
          </div>

          <div v-else class="service-message-list">
            <article
              v-for="(message, index) in messages"
              :key="`${message.role}-${index}-${message.content}`"
              class="service-message"
              :class="`service-message--${message.role}`"
            >
              <div class="service-message__bubble">
                <div class="service-message__content">{{ message.content }}</div>
                <div v-if="visibleSuggestions(message).length" class="service-message__tips">
                  <div class="service-message__tips-title">{{ text.suggestionTitle }}</div>
                  <div
                    v-for="suggestion in visibleSuggestions(message)"
                    :key="suggestion"
                    class="service-message__tip"
                  >
                    {{ suggestion }}
                  </div>
                </div>
              </div>
            </article>
          </div>

          <div v-if="sending" class="service-message service-message--assistant">
            <div class="service-message__bubble service-message__bubble--loading">
              {{ text.loading }}
            </div>
          </div>
        </section>

        <section v-if="orderPickerVisible" class="service-picker">
          <div class="service-picker__header">
            <div class="service-picker__title">{{ text.pickOrderTitle }}</div>
            <button type="button" class="service-picker__close" @click="orderPickerVisible = false">
              {{ text.skipPickOrder }}
            </button>
          </div>

          <el-tabs v-model="activeOrderTab" class="service-picker__tabs">
            <el-tab-pane :label="text.buyerOrders" name="buyer" />
            <el-tab-pane :label="text.sellerOrders" name="seller" />
          </el-tabs>

          <div v-if="orderLoading" class="service-picker__state">{{ text.orderLoading }}</div>
          <div v-else-if="visibleOrders.length === 0" class="service-picker__state">{{ text.orderEmpty }}</div>
          <div v-else class="service-picker__list">
            <button
              v-for="order in visibleOrders"
              :key="`${activeOrderTab}-${order.id}`"
              type="button"
              class="service-order-card"
              :class="{ 'is-active': Number(selectedOrder?.id) === Number(order.id) }"
              @click="handleOrderSelect(order)"
            >
              <img
                :src="order.productCover || '/placeholder.png'"
                :alt="order.productTitle || text.defaultOrderTitle"
                class="service-order-card__cover"
              />
              <div class="service-order-card__main">
                <div class="service-order-card__title">{{ order.productTitle || text.defaultOrderTitle }}</div>
                <div class="service-order-card__meta">
                  <span>{{ orderStatusText(order.orderStatus) }}</span>
                  <strong>{{ formatPrice(order.price) }}</strong>
                </div>
                <div class="service-order-card__time">{{ formatTime(order.createTime) }}</div>
              </div>
            </button>
          </div>
        </section>
      </div>

      <footer class="service-editor">
        <el-input
          v-model="inputText"
          type="textarea"
          resize="none"
          :rows="2"
          :placeholder="text.inputPlaceholder"
          @keydown.enter.exact.prevent="submitQuestion"
        />
        <div class="service-editor__footer">
          <span class="service-editor__hint">{{ text.editorHint }}</span>
          <el-button type="primary" :loading="sending" :disabled="!inputText.trim()" @click="submitQuestion">
            {{ text.send }}
          </el-button>
        </div>
      </footer>
    </section>
  </el-drawer>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { Close } from '@element-plus/icons-vue'
import { aiCustomerServiceApi, orderApi } from '../api'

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

const text = {
  title: '\u5728\u7ebf\u5ba2\u670d',
  greeting: '\u4f60\u597d\uff0c\u8bf7\u95ee\u6709\u4ec0\u4e48\u53ef\u4ee5\u5e2e\u4f60\uff1f',
  currentOrderLabel: '\u5f53\u524d\u54a8\u8be2\u8ba2\u5355\uff1a',
  defaultOrderTitle: '\u8ba2\u5355\u5546\u54c1',
  changeOrder: '\u66f4\u6362',
  suggestionTitle: '\u4f60\u53ef\u4ee5\uff1a',
  loading: '\u6b63\u5728\u67e5\u770b\u4e2d...',
  pickOrderTitle: '\u9009\u62e9\u76f8\u5173\u8ba2\u5355',
  skipPickOrder: '\u6682\u4e0d\u9009\u62e9',
  buyerOrders: '\u6211\u4e70\u5230\u7684',
  sellerOrders: '\u6211\u5356\u51fa\u7684',
  orderLoading: '\u6b63\u5728\u52a0\u8f7d\u8ba2\u5355...',
  orderEmpty: '\u6682\u65e0\u53ef\u9009\u8ba2\u5355',
  inputPlaceholder: '\u8bf7\u8f93\u5165\u4f60\u7684\u95ee\u9898',
  editorHint: '\u6309 Enter \u53d1\u9001\uff0cShift + Enter \u6362\u884c',
  send: '\u53d1\u9001',
  needOrderContext: '\u8fd9\u4e2a\u95ee\u9898\u9700\u8981\u7ed3\u5408\u5177\u4f53\u8ba2\u5355\u67e5\u770b\uff0c\u4f60\u53ef\u4ee5\u9009\u62e9\u4e00\u7b14\u76f8\u5173\u8ba2\u5355',
  emptyAnswer: '\u6682\u65f6\u6ca1\u6709\u6536\u5230\u5ba2\u670d\u56de\u590d\uff0c\u8bf7\u7a0d\u540e\u518d\u8bd5\u3002'
}

const quickActions = [
  {
    label: '\u8ba2\u5355\u95ee\u9898',
    value: '\u6211\u60f3\u54a8\u8be2\u8ba2\u5355\u95ee\u9898'
  },
  {
    label: '\u9000\u6b3e\u95ee\u9898',
    value: '\u6211\u60f3\u54a8\u8be2\u9000\u6b3e\u95ee\u9898'
  },
  {
    label: '\u7269\u6d41\u95ee\u9898',
    value: '\u6211\u60f3\u54a8\u8be2\u7269\u6d41\u95ee\u9898'
  }
]

const contextualCuePattern = /(?:\u6211\u7684|\u8fd9\u7b14|\u8fd9\u4e2a|\u5f53\u524d|\u4e3a\u4ec0\u4e48|\u600e\u4e48|\u4ec0\u4e48\u610f\u601d|\u770b\u4e0d\u5230|\u4e0d\u80fd|\u5931\u8d25|\u72b6\u6001|\u53d6\u6d88|\u53d1\u8d27|\u6536\u8d27|\u8fd0\u5355|\u5feb\u9012|\u9000\u6b3e\u4e2d|\u5f85\u53d1\u8d27|\u5f85\u6536\u8d27|\u5df2\u53d1\u8d27|\u5df2\u9000\u6b3e|\u5356\u5bb6|\u4e70\u5bb6)/i
const orderSubjectPattern = /(?:\u8ba2\u5355|\u9000\u6b3e|\u9000\u8d27|\u7269\u6d41|\u552e\u540e)/i
const genericQuestionPattern = /^(?:\u6211\u60f3\u54a8\u8be2)?(?:\u8ba2\u5355|\u9000\u6b3e|\u7269\u6d41)\u95ee\u9898$|(?:\u89c4\u5219|\u6d41\u7a0b|\u8bf4\u660e|\u4ecb\u7ecd)$/
const suggestionTailPattern = /(?:\u4e0b\u4e00\u6b65|\u5efa\u8bae|\u4f60\u53ef\u4ee5)/

const inputText = ref('')
const sending = ref(false)
const messageListRef = ref(null)
const messages = ref([])
const orderPickerVisible = ref(false)
const activeOrderTab = ref('buyer')
const pendingQuestion = ref('')
const selectedOrder = ref(null)
const buyerOrders = ref([])
const sellerOrders = ref([])
const orderLoading = ref(false)

const drawerVisible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const visibleOrders = computed(() => {
  return activeOrderTab.value === 'buyer' ? buyerOrders.value : sellerOrders.value
})

watch(() => props.orderId, async (value) => {
  if (!drawerVisible.value) {
    return
  }
  await preloadRouteOrder(value)
})

async function handleOpened() {
  await preloadRouteOrder(props.orderId)
  scrollToBottom()
}

async function submitQuestion() {
  const question = inputText.value.trim()
  if (!question || sending.value) {
    return
  }

  messages.value.push({
    role: 'user',
    content: question,
    suggestions: []
  })
  inputText.value = ''
  scrollToBottom()

  if (needsOrderContext(question) && !selectedOrder.value) {
    pendingQuestion.value = question
    messages.value.push({
      role: 'assistant',
      content: text.needOrderContext,
      suggestions: []
    })
    await openOrderPicker()
    return
  }

  await requestAnswer(question, selectedOrder.value)
}

function sendPresetQuestion(question) {
  inputText.value = question
  submitQuestion()
}

function needsOrderContext(question) {
  const normalizedQuestion = `${question || ''}`.trim()
  if (!normalizedQuestion) {
    return false
  }
  if (genericQuestionPattern.test(normalizedQuestion) && !contextualCuePattern.test(normalizedQuestion)) {
    return false
  }
  return orderSubjectPattern.test(normalizedQuestion) && contextualCuePattern.test(normalizedQuestion)
}

async function openOrderPicker() {
  orderPickerVisible.value = true
  await ensureOrderOptions()
  scrollToBottom()
}

async function ensureOrderOptions() {
  if (orderLoading.value || buyerOrders.value.length || sellerOrders.value.length) {
    return
  }

  orderLoading.value = true
  try {
    const [buyerRes, sellerRes] = await Promise.allSettled([
      orderApi.buyerOrders({ pageNum: 1, pageSize: 20 }),
      orderApi.sellerOrders({ pageNum: 1, pageSize: 20 })
    ])

    buyerOrders.value = buyerRes.status === 'fulfilled' ? (buyerRes.value.data?.list || []) : []
    sellerOrders.value = sellerRes.status === 'fulfilled' ? (sellerRes.value.data?.list || []) : []
  } finally {
    orderLoading.value = false
  }
}

async function handleOrderSelect(order) {
  selectedOrder.value = order
  orderPickerVisible.value = false

  if (pendingQuestion.value) {
    const question = pendingQuestion.value
    pendingQuestion.value = ''
    await requestAnswer(question, order)
  }
}

async function requestAnswer(question, order) {
  sending.value = true
  try {
    const response = await aiCustomerServiceApi.chat({
      message: question,
      orderId: order?.id,
      scene: props.scene || undefined
    })

    messages.value.push({
      role: 'assistant',
      content: response.data?.answer || text.emptyAnswer,
      suggestions: response.data?.suggestions || []
    })
  } catch (error) {
    console.error(error)
    messages.value.push({
      role: 'assistant',
      content: error.response?.data?.message || text.emptyAnswer,
      suggestions: []
    })
  } finally {
    sending.value = false
    scrollToBottom()
  }
}

async function preloadRouteOrder(orderId) {
  const numericOrderId = Number(orderId)
  if (!Number.isFinite(numericOrderId) || numericOrderId <= 0) {
    return
  }

  if (Number(selectedOrder.value?.id) === numericOrderId) {
    return
  }

  try {
    const response = await orderApi.detail(numericOrderId)
    selectedOrder.value = response.data || null
  } catch (error) {
    console.error(error)
  }
}

function visibleSuggestions(message) {
  if (!message?.suggestions?.length) {
    return []
  }

  const tail = `${message.content || ''}`.slice(-120)
  if (suggestionTailPattern.test(tail)) {
    return []
  }
  return message.suggestions.slice(0, 2)
}

function orderStatusText(status) {
  return {
    0: '\u5f85\u4ed8\u6b3e',
    1: '\u5f85\u53d1\u8d27',
    2: '\u5f85\u6536\u8d27',
    3: '\u5df2\u5b8c\u6210',
    4: '\u5df2\u53d6\u6d88',
    5: '\u9000\u6b3e\u4e2d',
    6: '\u5df2\u9000\u6b3e'
  }[status] || '\u672a\u77e5\u72b6\u6001'
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') {
    return '\uffe50.00'
  }
  return `\uffe5${Number(value).toFixed(2)}`
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  }) : ''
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
  sending.value = false
  messages.value = []
  orderPickerVisible.value = false
  activeOrderTab.value = 'buyer'
  pendingQuestion.value = ''
  buyerOrders.value = []
  sellerOrders.value = []
  orderLoading.value = false
  selectedOrder.value = null
}
</script>

<style scoped>
:deep(.online-customer-service-drawer) {
  width: min(460px, calc(100vw - 24px)) !important;
  height: calc(100vh - 24px);
  margin: 12px;
  border-radius: 24px 0 0 24px;
  overflow: hidden;
  background: var(--card-bg-color, #ffffff);
  box-shadow: 0 18px 42px rgba(15, 23, 42, 0.12);
}

:deep(.online-customer-service-drawer .el-drawer__body) {
  padding: 0;
}

.service-drawer {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #fcfcfd 0%, var(--page-bg-color, #f4f5f7) 100%);
}

.service-drawer__header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 22px 22px 18px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  background: rgba(255, 255, 255, 0.94);
}

.service-drawer__header h3 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: #111827;
}

.service-drawer__header p {
  margin: 6px 0 0;
  color: #6b7280;
  font-size: 13px;
}

.service-drawer__close {
  width: 36px;
  height: 36px;
  border: 0;
  border-radius: 12px;
  background: #f4f5f7;
  color: #1c1c1e;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: background-color 0.2s ease, transform 0.2s ease;
}

.service-drawer__close:hover {
  background: #e9ebef;
  transform: translateY(-1px);
}

.service-order-banner {
  margin: 14px 20px 0;
  padding: 10px 14px;
  border-radius: 14px;
  background: #ffffff;
  border: 1px solid rgba(15, 23, 42, 0.08);
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.service-order-banner__label {
  color: #64748b;
  font-size: 12px;
}

.service-order-banner__value {
  color: #111827;
  font-size: 13px;
  font-weight: 600;
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.service-order-banner__action {
  border: 0;
  background: transparent;
  color: #1c1c1e;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.service-drawer__body {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 14px 20px 0;
}

.service-chat {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

.service-welcome {
  padding: 8px 0 4px;
}

.service-welcome__copy {
  color: #111827;
  font-size: 15px;
  font-weight: 600;
}

.service-welcome__actions {
  margin-top: 14px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.service-welcome__action {
  border: 1px solid rgba(15, 23, 42, 0.08);
  background: #ffffff;
  color: #1c1c1e;
  border-radius: 16px;
  padding: 10px 14px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
}

.service-welcome__action:hover {
  border-color: rgba(15, 23, 42, 0.16);
  transform: translateY(-1px);
  box-shadow: 0 10px 20px rgba(15, 23, 42, 0.06);
}

.service-message-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.service-message {
  display: flex;
}

.service-message--assistant {
  justify-content: flex-start;
}

.service-message--user {
  justify-content: flex-end;
}

.service-message__bubble {
  max-width: 88%;
  padding: 13px 15px;
  border-radius: 18px;
  background: #ffffff;
  border: 1px solid rgba(15, 23, 42, 0.08);
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.05);
}

.service-message__bubble--loading {
  color: #6b7280;
}

.service-message--user .service-message__bubble {
  background: #1c1c1e;
  border-color: #1c1c1e;
  color: #ffffff;
}

.service-message__content {
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
}

.service-message__tips {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed rgba(15, 23, 42, 0.08);
}

.service-message__tips-title {
  font-size: 12px;
  color: #64748b;
}

.service-message__tip {
  margin-top: 6px;
  font-size: 13px;
  color: #1f2937;
  line-height: 1.6;
}

.service-message--user .service-message__tips {
  display: none;
}

.service-picker {
  max-height: 42%;
  display: flex;
  flex-direction: column;
  border-radius: 20px 20px 0 0;
  background: rgba(255, 255, 255, 0.97);
  border: 1px solid rgba(15, 23, 42, 0.08);
  overflow: hidden;
}

.service-picker__header {
  padding: 16px 16px 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.service-picker__title {
  font-size: 15px;
  font-weight: 700;
  color: #111827;
}

.service-picker__close {
  border: 0;
  background: transparent;
  color: #6b7280;
  font-size: 12px;
  cursor: pointer;
}

.service-picker__tabs {
  padding: 0 12px;
}

.service-picker__state {
  padding: 24px 16px;
  color: #6b7280;
  text-align: center;
  font-size: 13px;
}

.service-picker__list {
  flex: 1;
  overflow-y: auto;
  padding: 0 16px 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.service-order-card {
  width: 100%;
  display: flex;
  gap: 12px;
  padding: 12px;
  border: 1px solid rgba(15, 23, 42, 0.08);
  border-radius: 16px;
  background: #ffffff;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, transform 0.2s ease;
}

.service-order-card:hover,
.service-order-card.is-active {
  border-color: rgba(28, 28, 30, 0.18);
  box-shadow: 0 12px 24px rgba(15, 23, 42, 0.06);
  transform: translateY(-1px);
}

.service-order-card__cover {
  width: 62px;
  height: 62px;
  border-radius: 12px;
  object-fit: cover;
  flex-shrink: 0;
}

.service-order-card__main {
  flex: 1;
  min-width: 0;
}

.service-order-card__title {
  font-size: 14px;
  font-weight: 600;
  color: #111827;
  line-height: 1.5;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.service-order-card__meta {
  margin-top: 8px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  color: #374151;
  font-size: 13px;
}

.service-order-card__meta strong {
  font-weight: 700;
}

.service-order-card__time {
  margin-top: 8px;
  color: #9ca3af;
  font-size: 12px;
}

.service-editor {
  padding: 16px 20px 20px;
  border-top: 1px solid rgba(15, 23, 42, 0.06);
  background: rgba(255, 255, 255, 0.94);
}

.service-editor__footer {
  margin-top: 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.service-editor__hint {
  color: #6b7280;
  font-size: 12px;
}

@media (max-width: 768px) {
  :deep(.online-customer-service-drawer) {
    width: 100vw !important;
    height: 100vh;
    margin: 0;
    border-radius: 0;
  }

  .service-drawer__header,
  .service-drawer__body,
  .service-editor {
    padding-left: 16px;
    padding-right: 16px;
  }

  .service-picker {
    max-height: 48%;
  }

  .service-editor__footer {
    flex-direction: column;
    align-items: stretch;
  }

  .service-message__bubble {
    max-width: 100%;
  }
}
</style>
