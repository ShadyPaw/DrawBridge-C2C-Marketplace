<template>
  <el-drawer
    v-model="drawerVisible"
    direction="rtl"
    size="460px"
    :with-header="false"
    destroy-on-close
    append-to-body
    custom-class="customer-service-drawer"
    @opened="handleOpened"
    @closed="handleClosed"
  >
    <section class="service-panel">
      <header class="service-header">
        <div class="service-header__title">
          <h3>在线客服</h3>
          <p>你好，请问有什么可以帮你？</p>
        </div>
        <button type="button" class="service-close" @click="drawerVisible = false">
          <el-icon><Close /></el-icon>
        </button>
      </header>

      <div v-if="selectedOrder" class="service-order-bar">
        <span class="service-order-bar__label">当前咨询订单：</span>
        <span class="service-order-bar__text">
          {{ selectedOrder.productTitle || '订单' }} / {{ orderStatusText(selectedOrder.orderStatus) }}
        </span>
        <button type="button" class="service-order-bar__action" @click="showOrderSelector">
          更换
        </button>
      </div>

      <div class="service-main">
        <section ref="messageListRef" class="service-messages">
          <div v-if="messages.length === 0" class="service-welcome">
            <div class="service-welcome__text">你好，请问有什么可以帮你？</div>
            <div class="service-quick-actions">
              <button type="button" class="service-quick-action" @click="sendPresetQuestion('我想咨询订单问题')">
                订单问题
              </button>
              <button type="button" class="service-quick-action" @click="sendPresetQuestion('我想咨询退款问题')">
                退款问题
              </button>
              <button type="button" class="service-quick-action" @click="sendPresetQuestion('我想咨询物流问题')">
                物流问题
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
                <div v-if="renderedSuggestions(message).length" class="service-suggestion-list">
                  <div class="service-suggestion-list__title">你可以：</div>
                  <div
                    v-for="suggestion in renderedSuggestions(message)"
                    :key="suggestion"
                    class="service-suggestion-list__item"
                  >
                    {{ suggestion }}
                  </div>
                </div>
              </div>
            </article>
          </div>

          <div v-if="sending" class="service-message service-message--assistant">
            <div class="service-message__bubble service-message__bubble--loading">
              正在查看中...
            </div>
          </div>
        </section>

        <section v-if="orderSelectorVisible" class="service-order-picker">
          <div class="service-order-picker__header">
            <div class="service-order-picker__title">选择相关订单</div>
            <button type="button" class="service-order-picker__close" @click="orderSelectorVisible = false">
              暂不选择
            </button>
          </div>

          <el-tabs v-model="activeOrderTab" class="service-order-tabs">
            <el-tab-pane label="我买到的" name="buyer" />
            <el-tab-pane label="我卖出的" name="seller" />
          </el-tabs>

          <div v-if="orderLoading" class="service-order-picker__state">
            正在加载订单...
          </div>
          <div v-else-if="visibleOrders.length === 0" class="service-order-picker__state">
            暂无可选订单
          </div>
          <div v-else class="service-order-list">
            <button
              v-for="order in visibleOrders"
              :key="`${activeOrderTab}-${order.id}`"
              type="button"
              class="service-order-card"
              :class="{ 'is-active': Number(selectedOrder?.id) === Number(order.id) }"
              @click="handleOrderSelect(order)"
            >
              <img :src="order.productCover || '/placeholder.png'" :alt="order.productTitle" class="service-order-card__image" />
              <div class="service-order-card__main">
                <div class="service-order-card__title">{{ order.productTitle || '订单商品' }}</div>
                <div class="service-order-card__meta">
                  <span>{{ orderStatusText(order.orderStatus) }}</span>
                  <span>{{ formatPrice(order.price) }}</span>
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
          placeholder="请输入问题"
          @keydown.enter.exact.prevent="submitQuestion"
        />
        <div class="service-editor__footer">
          <span class="service-editor__hint">按 Enter 发送，Shift + Enter 换行</span>
          <el-button type="primary" :loading="sending" :disabled="!inputText.trim()" @click="submitQuestion">
            发送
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

const ORDER_RELATED_PATTERN = /(订单|退款|退货|取消|物流|发货|快递|运单|收货|卖家|买家|状态|售后)/

const inputText = ref('')
const sending = ref(false)
const messageListRef = ref(null)
const messages = ref([])
const orderSelectorVisible = ref(false)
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

const visibleOrders = computed(() => activeOrderTab.value === 'buyer' ? buyerOrders.value : sellerOrders.value)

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

  messages.value.push({ role: 'user', content: question, suggestions: [] })
  inputText.value = ''
  scrollToBottom()

  if (needsOrderContext(question) && !selectedOrder.value) {
    pendingQuestion.value = question
    messages.value.push({
      role: 'assistant',
      content: '这个问题需要结合具体订单查看，你可以选择一笔相关订单',
      suggestions: []
    })
    await showOrderSelector()
    return
  }

  await requestAnswer(question, selectedOrder.value)
}

function sendPresetQuestion(question) {
  inputText.value = question
  submitQuestion()
}

function needsOrderContext(question) {
  return ORDER_RELATED_PATTERN.test(question)
}

async function showOrderSelector() {
  orderSelectorVisible.value = true
  await ensureOrderOptions()
  scrollToBottom()
}

async function ensureOrderOptions() {
  if (buyerOrders.value.length || sellerOrders.value.length || orderLoading.value) {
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
  orderSelectorVisible.value = false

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
      content: response.data?.answer || '暂时没有收到客服回复，请稍后再试。',
      suggestions: response.data?.suggestions || []
    })
  } catch (error) {
    console.error(error)
    messages.value.push({
      role: 'assistant',
      content: error.response?.data?.message || '暂时没有收到客服回复，请稍后再试。',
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
    if (!pendingQuestion.value) {
      selectedOrder.value = null
    }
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
    selectedOrder.value = null
  }
}

function renderedSuggestions(message) {
  if (!message?.suggestions?.length) {
    return []
  }

  const tail = `${message.content || ''}`.slice(-120)
  if (/(下一步|建议|你可以)/.test(tail)) {
    return []
  }
  return message.suggestions.slice(0, 2)
}

function orderStatusText(status) {
  return {
    0: '待支付',
    1: '待发货',
    2: '待收货',
    3: '已完成',
    4: '已取消',
    5: '退款中',
    6: '已退款'
  }[status] || '未知状态'
}

function formatTime(value) {
  return value ? new Date(value).toLocaleDateString('zh-CN', { month: 'numeric', day: 'numeric' }) : ''
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') {
    return '￥0.00'
  }
  return `￥${Number(value).toFixed(2)}`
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
  orderSelectorVisible.value = false
  activeOrderTab.value = 'buyer'
  pendingQuestion.value = ''
  buyerOrders.value = []
  sellerOrders.value = []
  orderLoading.value = false
  selectedOrder.value = null
}
</script>

<style scoped>
:deep(.customer-service-drawer) {
  width: min(460px, calc(100vw - 24px)) !important;
  height: calc(100vh - 24px);
  margin: 12px;
  border-radius: 24px 0 0 24px;
  overflow: hidden;
  background: #fff;
  box-shadow: 0 18px 42px rgba(15, 23, 42, 0.12);
}

:deep(.customer-service-drawer .el-drawer__body) {
  padding: 0;
}

.service-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: linear-gradient(180deg, #fcfcfd 0%, #f5f6f8 100%);
}

.service-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding: 22px 22px 18px;
  border-bottom: 1px solid rgba(15, 23, 42, 0.06);
  background: rgba(255, 255, 255, 0.92);
}

.service-header__title h3 {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: #111827;
}

.service-header__title p {
  margin: 6px 0 0;
  color: #6b7280;
  font-size: 13px;
}

.service-close {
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

.service-close:hover {
  background: #e9ebef;
  transform: translateY(-1px);
}

.service-order-bar {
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

.service-order-bar__label {
  color: #64748b;
  font-size: 12px;
}

.service-order-bar__text {
  color: #111827;
  font-size: 13px;
  font-weight: 600;
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.service-order-bar__action {
  border: 0;
  background: transparent;
  color: #1c1c1e;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.service-main {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 14px 20px 0;
}

.service-messages {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding-right: 4px;
}

.service-welcome {
  padding: 8px 0 4px;
}

.service-welcome__text {
  color: #111827;
  font-size: 15px;
  font-weight: 600;
}

.service-quick-actions {
  margin-top: 14px;
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.service-quick-action {
  border: 1px solid rgba(15, 23, 42, 0.08);
  background: #fff;
  color: #1c1c1e;
  border-radius: 16px;
  padding: 10px 14px;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: border-color 0.2s ease, transform 0.2s ease, box-shadow 0.2s ease;
}

.service-quick-action:hover {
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
  background: #fff;
  border: 1px solid rgba(15, 23, 42, 0.08);
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.05);
}

.service-message__bubble--loading {
  color: #6b7280;
}

.service-message--user .service-message__bubble {
  background: #1c1c1e;
  border-color: #1c1c1e;
  color: #fff;
}

.service-message__content {
  line-height: 1.8;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
}

.service-suggestion-list {
  margin-top: 10px;
  padding-top: 10px;
  border-top: 1px dashed rgba(15, 23, 42, 0.08);
}

.service-suggestion-list__title {
  font-size: 12px;
  color: #64748b;
}

.service-suggestion-list__item {
  margin-top: 6px;
  font-size: 13px;
  color: #1f2937;
  line-height: 1.6;
}

.service-message--user .service-suggestion-list,
.service-message--user .service-suggestion-list__title,
.service-message--user .service-suggestion-list__item {
  display: none;
}

.service-order-picker {
  max-height: 42%;
  display: flex;
  flex-direction: column;
  border-radius: 20px 20px 0 0;
  background: rgba(255, 255, 255, 0.96);
  border: 1px solid rgba(15, 23, 42, 0.08);
  overflow: hidden;
}

.service-order-picker__header {
  padding: 16px 16px 10px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.service-order-picker__title {
  font-size: 15px;
  font-weight: 700;
  color: #111827;
}

.service-order-picker__close {
  border: 0;
  background: transparent;
  color: #6b7280;
  font-size: 12px;
  cursor: pointer;
}

.service-order-tabs {
  padding: 0 12px;
}

.service-order-picker__state {
  padding: 24px 16px;
  color: #6b7280;
  text-align: center;
  font-size: 13px;
}

.service-order-list {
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
  background: #fff;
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

.service-order-card__image {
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

.service-order-card__time {
  margin-top: 8px;
  color: #9ca3af;
  font-size: 12px;
}

.service-editor {
  padding: 16px 20px 20px;
  border-top: 1px solid rgba(15, 23, 42, 0.06);
  background: rgba(255, 255, 255, 0.92);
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
  :deep(.customer-service-drawer) {
    width: 100vw !important;
    height: 100vh;
    margin: 0;
    border-radius: 0;
  }

  .service-header,
  .service-main,
  .service-editor {
    padding-left: 16px;
    padding-right: 16px;
  }

  .service-order-picker {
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
