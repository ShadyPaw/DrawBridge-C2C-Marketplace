<template>
  <div class="order-detail-page container" v-if="order">
    <div class="detail-card card">
      <div class="order-status-bar" :class="'status-' + order.orderStatus">
        <el-icon :size="32"><component :is="statusIcon" /></el-icon>
        <div class="status-copy">
          <div class="os-text">{{ orderStatusText(order.orderStatus) }}</div>
          <div class="os-sub">{{ statusSubText }}</div>
        </div>
      </div>

      <div v-if="order.orderStatus === 0" class="payment-panel pending-panel">
        <div>
          <div class="panel-title">待支付</div>
          <div class="panel-text">订单已创建成功，请先完成本次模拟支付。</div>
        </div>
        <div class="payment-side">
          <div class="pay-amount-label">支付金额</div>
          <div class="pay-amount">￥{{ formatPrice(order.price) }}</div>
          <el-button type="primary" size="large" :loading="paying" @click="handlePay">去支付</el-button>
        </div>
      </div>

      <div v-else-if="order.orderStatus === 1" class="payment-panel success-panel">
        <div>
          <div class="panel-title">已支付，等待卖家发货</div>
          <div class="panel-text">订单已进入待发货阶段，如需取消本次交易，请走退款申请流程。</div>
          <div v-if="showRefundRejectedHint" class="panel-tip panel-tip--warning">
            上次退款申请未通过{{ order.refundRejectReason ? `：${order.refundRejectReason}` : '。' }}
          </div>
        </div>
        <div class="payment-side payment-side--actions">
          <div class="panel-meta">支付时间：{{ formatTime(order.payTime) || '刚刚' }}</div>
          <el-button
            v-if="canApplyRefund"
            type="warning"
            plain
            size="large"
            :loading="refunding"
            @click="handleApplyRefund"
          >
            申请退款
          </el-button>
        </div>
      </div>

      <div v-else-if="order.orderStatus === 2" class="payment-panel shipping-panel">
        <div>
          <div class="panel-title">卖家已发货</div>
          <div class="panel-text">请关注下方物流进度，收到商品后再确认收货。</div>
        </div>
        <div class="panel-meta">发货时间：{{ formatTime(order.shipTime) || '-' }}</div>
      </div>

      <div v-else-if="order.orderStatus === 3" class="payment-panel complete-panel">
        <div>
          <div class="panel-title">交易已完成</div>
          <div class="panel-text">买家已确认收货，本次订单已完成。</div>
        </div>
        <div class="panel-meta">完成时间：{{ formatTime(order.receiveTime) || '-' }}</div>
      </div>

      <div v-else-if="order.orderStatus === 5" class="payment-panel refunding-panel">
        <div>
          <div class="panel-title">退款处理中</div>
          <div class="panel-text">退款申请已提交，正在等待卖家处理，本阶段不会展示完整物流信息。</div>
        </div>
        <div class="panel-meta">申请时间：{{ formatTime(order.refundApplyTime) || '-' }}</div>
      </div>

      <div v-else-if="order.orderStatus === 6" class="payment-panel refunded-panel">
        <div>
          <div class="panel-title">已退款</div>
          <div class="panel-text">卖家已同意退款，本次交易已关闭，商品会重新回到在售状态。</div>
        </div>
        <div class="panel-meta">退款完成时间：{{ formatTime(order.refundFinishTime) || '-' }}</div>
      </div>

      <el-divider />

      <div class="order-product" @click="goProduct">
        <img :src="order.productCover || '/placeholder.png'" :alt="order.productTitle" />
        <div class="op-info">
          <div class="op-title">{{ order.productTitle }}</div>
          <div class="op-price price">￥{{ formatPrice(order.price) }}</div>
          <div class="op-status">当前订单状态：{{ orderStatusText(order.orderStatus) }}</div>
        </div>
      </div>

      <template v-if="showPendingShipmentNotice">
        <el-divider />
        <div class="logistics-section logistics-compact">
          <div class="section-title">履约进度</div>
          <div class="section-subtitle">已支付，等待卖家发货。</div>
          <div class="compact-logistics-text">卖家发货后将显示物流公司、运单号和完整物流进度。</div>
        </div>
      </template>

      <template v-if="showFullLogistics">
        <el-divider />
        <div class="logistics-section">
          <div class="section-header">
            <div>
              <div class="section-title">物流信息</div>
              <div class="section-subtitle">{{ logisticsHintText }}</div>
            </div>
            <el-tag :type="logisticsTagType" effect="light">{{ logisticsStatusText }}</el-tag>
          </div>

          <div class="logistics-meta">
            <div class="meta-item">
              <span>物流公司</span>
              <strong>{{ order.demoLogistics.carrierName }}</strong>
            </div>
            <div class="meta-item">
              <span>物流单号</span>
              <strong>{{ order.demoLogistics.trackingNo }}</strong>
            </div>
            <div class="meta-item">
              <span>发货地</span>
              <strong>{{ order.demoLogistics.originCity }}</strong>
            </div>
            <div class="meta-item">
              <span>收货地</span>
              <strong>{{ order.demoLogistics.destinationCity }}</strong>
            </div>
          </div>

          <div class="route-chip">{{ order.demoLogistics.originCity }} -> {{ order.demoLogistics.destinationCity }}</div>

          <div class="logistics-timeline">
            <div v-for="item in logisticsTimeline" :key="item.stage" class="timeline-item" :class="timelineClass(item.stage)">
              <div class="timeline-dot"></div>
              <div class="timeline-content">
                <div class="timeline-title">{{ item.title }}</div>
                <div class="timeline-desc">{{ item.desc }}</div>
              </div>
            </div>
          </div>

          <div class="logistics-footer">
            最近更新时间：{{ formatTime(order.demoLogistics.lastAdvancedAt || order.demoLogistics.createTime) || '刚刚' }}
          </div>
        </div>
      </template>

      <el-divider />

      <el-descriptions title="订单信息" :column="2" border>
        <el-descriptions-item label="订单编号">{{ order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ formatTime(order.createTime) }}</el-descriptions-item>
        <el-descriptions-item label="订单状态">{{ orderStatusText(order.orderStatus) }}</el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ formatTime(order.payTime) || '-' }}</el-descriptions-item>
        <el-descriptions-item label="卖家">{{ order.sellerNickname }}</el-descriptions-item>
        <el-descriptions-item label="买家">{{ order.buyerNickname }}</el-descriptions-item>
        <el-descriptions-item label="收货人">{{ receiverText }}</el-descriptions-item>
        <el-descriptions-item label="收货地址">{{ order.fullAddress || '-' }}</el-descriptions-item>
        <el-descriptions-item v-if="order.refundReason" label="退款原因" :span="2">{{ order.refundReason }}</el-descriptions-item>
        <el-descriptions-item v-if="order.refundApplyTime" label="退款申请时间">{{ formatTime(order.refundApplyTime) }}</el-descriptions-item>
        <el-descriptions-item v-if="order.refundFinishTime" label="退款完成时间">{{ formatTime(order.refundFinishTime) }}</el-descriptions-item>
        <el-descriptions-item v-if="order.refundRejectReason" label="退款拒绝原因" :span="2">{{ order.refundRejectReason }}</el-descriptions-item>
        <el-descriptions-item v-if="order.remark" label="备注" :span="2">{{ order.remark }}</el-descriptions-item>
      </el-descriptions>

      <div class="detail-actions">
        <el-button v-if="canReceive" type="success" round :loading="receiving" @click="handleReceive">确认收货</el-button>
        <el-button round @click="goProduct">查看商品</el-button>
        <el-button round @click="router.push('/my/orders')">返回我的订单</el-button>
      </div>
    </div>
  </div>

  <div v-else class="order-detail-page container">
    <div class="detail-card card empty-card">
      <div class="panel-title">订单信息暂时不可用</div>
      <div class="panel-text">{{ pageError || '订单加载失败，请稍后重试。' }}</div>
      <div class="detail-actions">
        <el-button type="primary" round @click="loadOrder">重新加载</el-button>
        <el-button round @click="router.push('/my/orders')">返回我的订单</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '../api'
import { useUserStore } from '../stores/user'

const LOGISTICS_STAGES = [
  { stage: 0, title: '运单已生成', desc: '物流单已生成，等待系统同步揽收。' },
  { stage: 1, title: '等待揽收', desc: '包裹正在等待快递员揽收。' },
  { stage: 2, title: '包裹已揽收', desc: '包裹已揽收，准备发往下一站。' },
  { stage: 3, title: '运输中', desc: '包裹正在运输途中。' },
  { stage: 4, title: '到达目的地城市', desc: '包裹已到达收货城市。' },
  { stage: 5, title: '派送中', desc: '包裹正在派送，请留意签收。' },
  { stage: 6, title: '已送达，等待确认收货', desc: '包裹已送达，请确认收货完成交易。' }
]

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const order = ref(null)
const paying = ref(false)
const receiving = ref(false)
const refunding = ref(false)
const pageError = ref('')

onMounted(() => {
  loadOrder()
})

const receiverText = computed(() => {
  if (!order.value) return '-'
  const name = order.value.receiverName || ''
  const phone = order.value.receiverPhone || ''
  return `${name} ${phone}`.trim() || '-'
})

const isBuyer = computed(() => Number(userStore.userId) === Number(order.value?.buyerId))
const canApplyRefund = computed(() => isBuyer.value && order.value?.orderStatus === 1)
const showRefundRejectedHint = computed(() => order.value?.orderStatus === 1 && Boolean(order.value?.refundRejectReason))
const showPendingShipmentNotice = computed(() => order.value?.orderStatus === 1)
const showFullLogistics = computed(() => Boolean((order.value?.orderStatus === 2 || order.value?.orderStatus === 3) && order.value?.demoLogistics))
const logisticsStage = computed(() => order.value?.demoLogistics?.logisticsStage ?? -1)
const canReceive = computed(() => {
  return isBuyer.value && order.value?.orderStatus === 2 && logisticsStage.value === 6
})

const statusIcon = computed(() => {
  const iconMap = {
    0: 'Timer',
    1: 'CircleCheck',
    2: 'Van',
    3: 'Box',
    4: 'CircleClose',
    5: 'Timer',
    6: 'CircleCheck'
  }
  return iconMap[order.value?.orderStatus] || 'Document'
})

const statusSubText = computed(() => {
  const textMap = {
    0: '请尽快完成支付，支付后订单会进入待发货状态。',
    1: '支付已完成，当前物流停留在待揽收，等待卖家发货。',
    2: '卖家已发货，物流会在你重新打开订单详情时继续推进。',
    3: '交易已完成，物流状态不再继续推进。',
    4: '订单已取消。',
    5: '退款申请已提交，等待卖家处理。',
    6: '退款已完成，本次交易已经关闭。'
  }
  return textMap[order.value?.orderStatus] || ''
})

const logisticsStatusText = computed(() => {
  const current = LOGISTICS_STAGES.find(item => item.stage === logisticsStage.value)
  return current?.title || '暂无物流信息'
})

const logisticsHintText = computed(() => {
  if (!showFullLogistics.value) return ''
  if (logisticsStage.value === 6 && order.value?.orderStatus === 2) {
    return '包裹已送达，请确认收货后完成交易。'
  }
  return '物流状态由后端按时间阈值推进，页面不会自行计时。'
})

const logisticsTagType = computed(() => {
  if (logisticsStage.value === 6) return 'success'
  if (logisticsStage.value <= 1) return 'warning'
  return 'info'
})

const logisticsTimeline = computed(() => LOGISTICS_STAGES)

async function loadOrder() {
  pageError.value = ''
  try {
    const response = await orderApi.detail(route.params.id)
    order.value = response.data
  } catch (error) {
    console.error(error)
    pageError.value = error.response?.data?.message || error.message || '订单加载失败，请稍后重试。'
    order.value = null
  }
}

async function handlePay() {
  if (!order.value || order.value.orderStatus !== 0 || paying.value) return

  try {
    await ElMessageBox.confirm('确认完成本次模拟支付吗？', '支付确认', {
      confirmButtonText: '确认支付',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  paying.value = true
  try {
    await orderApi.pay(order.value.id)
    await loadOrder()
    window.dispatchEvent(new Event('message-unread-refresh'))
    ElMessage.success('支付成功')
  } finally {
    paying.value = false
  }
}

async function handleApplyRefund() {
  if (!canApplyRefund.value || refunding.value) return

  let reason = ''
  try {
    const result = await ElMessageBox.prompt('请简要说明退款原因，卖家会看到这段说明。', '申请退款', {
      inputPlaceholder: '例如：暂时不需要了 / 地址填错了',
      inputValidator: (value) => {
        if (!value || !value.trim()) {
          return '请填写退款原因'
        }
        return true
      },
      confirmButtonText: '提交申请',
      cancelButtonText: '取消'
    })
    reason = result.value.trim()
  } catch {
    return
  }

  refunding.value = true
  try {
    await orderApi.applyRefund(order.value.id, reason)
    await loadOrder()
    window.dispatchEvent(new Event('message-unread-refresh'))
    ElMessage.success('退款申请已提交')
  } finally {
    refunding.value = false
  }
}

async function handleReceive() {
  if (!canReceive.value || receiving.value) return

  try {
    await ElMessageBox.confirm('确认已经收到商品，并完成本次交易吗？', '确认收货', {
      confirmButtonText: '确认收货',
      cancelButtonText: '再看看'
    })
  } catch {
    return
  }

  receiving.value = true
  try {
    await orderApi.receive(order.value.id)
    await loadOrder()
    window.dispatchEvent(new Event('message-unread-refresh'))
    ElMessage.success('确认收货成功')
  } finally {
    receiving.value = false
  }
}

function goProduct() {
  if (!order.value?.productId) return
  router.push(`/product/${order.value.productId}`)
}

function timelineClass(stage) {
  if (stage < logisticsStage.value) return 'done'
  if (stage === logisticsStage.value) return 'current'
  return 'pending'
}

function orderStatusText(status) {
  return {
    0: '待支付',
    1: '已支付 / 待发货',
    2: '待收货',
    3: '交易完成',
    4: '已取消',
    5: '退款中',
    6: '已退款'
  }[status] || '未知状态'
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : ''
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') return '0.00'
  return Number(value).toFixed(2)
}
</script>

<style scoped>
.order-detail-page {
  padding: 24px 20px 40px;
}

.detail-card {
  padding: 24px;
}

.empty-card {
  text-align: center;
}

.order-status-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 20px;
  border-radius: var(--radius-md);
}

.status-copy {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.status-0 {
  background: #fff7e6;
  color: #ad6800;
}

.status-1 {
  background: #edf9f0;
  color: #1f7a35;
}

.status-2 {
  background: var(--primary-bg);
  color: var(--primary-color);
}

.status-3 {
  background: #f6ffed;
  color: var(--success-color);
}

.status-4 {
  background: #fff2f0;
  color: var(--danger-color);
}

.status-5 {
  background: #fff7e6;
  color: #ad6800;
}

.status-6 {
  background: #f8fafc;
  color: #334155;
}

.os-text {
  font-size: 20px;
  font-weight: 700;
}

.os-sub {
  font-size: 13px;
  opacity: 0.85;
  line-height: 1.7;
}

.payment-panel {
  margin-top: 20px;
  padding: 20px;
  border-radius: 18px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.pending-panel {
  background: #fffdf5;
  border: 1px solid #f5deb3;
}

.success-panel,
.complete-panel {
  background: #f7fcf8;
  border: 1px solid #b7e4c1;
}

.shipping-panel {
  background: #f5f8ff;
  border: 1px solid #bfd4ff;
}

.refunding-panel {
  background: #fff8eb;
  border: 1px solid #f3d08b;
}

.refunded-panel {
  background: #f8fafc;
  border: 1px solid #d8e2f0;
}

.panel-title {
  font-size: 18px;
  font-weight: 700;
  color: #0f172a;
}

.panel-text,
.panel-meta {
  color: #475569;
  line-height: 1.7;
}

.panel-tip {
  margin-top: 10px;
  padding: 10px 12px;
  border-radius: 12px;
  font-size: 13px;
  line-height: 1.7;
}

.panel-tip--warning {
  background: rgba(245, 158, 11, 0.12);
  color: #92400e;
}

.payment-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 8px;
}

.payment-side--actions {
  min-width: 220px;
}

.pay-amount-label {
  font-size: 12px;
  color: #64748b;
}

.pay-amount {
  font-size: 28px;
  font-weight: 700;
  color: #dc2626;
}

.order-product {
  display: flex;
  gap: 16px;
  cursor: pointer;
  padding: 12px;
  border-radius: var(--radius-md);
  transition: background 0.2s;
}

.order-product:hover {
  background: var(--bg-color);
}

.order-product img {
  width: 88px;
  height: 88px;
  border-radius: 10px;
  object-fit: cover;
}

.op-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.op-title {
  font-size: 16px;
  font-weight: 600;
  color: #0f172a;
}

.op-price {
  width: fit-content;
}

.op-status {
  font-size: 13px;
  color: #64748b;
}

.logistics-section {
  padding: 20px;
  border-radius: 18px;
  background: linear-gradient(135deg, #f8fbff 0%, #fdfefe 100%);
  border: 1px solid #dbe7f5;
}

.logistics-compact {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.compact-logistics-text {
  color: #475569;
  line-height: 1.7;
}

.section-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
  margin-bottom: 18px;
}

.section-title {
  font-size: 18px;
  font-weight: 700;
  color: #0f172a;
}

.section-subtitle {
  margin-top: 6px;
  color: #64748b;
  line-height: 1.7;
}

.logistics-meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.meta-item {
  padding: 12px 14px;
  border-radius: 12px;
  background: #fff;
  border: 1px solid #e2e8f0;
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.meta-item span {
  color: #64748b;
  font-size: 13px;
}

.meta-item strong {
  color: #0f172a;
  font-size: 14px;
  font-weight: 600;
}

.route-chip {
  margin-top: 16px;
  display: inline-flex;
  padding: 8px 12px;
  border-radius: 999px;
  background: #eef5ff;
  color: #2563eb;
  font-weight: 600;
}

.logistics-timeline {
  margin-top: 18px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.timeline-item {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.timeline-dot {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  margin-top: 6px;
  background: #cbd5e1;
  flex-shrink: 0;
}

.timeline-content {
  flex: 1;
  padding-bottom: 6px;
  border-bottom: 1px dashed #e2e8f0;
}

.timeline-title {
  font-size: 14px;
  font-weight: 600;
  color: #0f172a;
}

.timeline-desc {
  margin-top: 4px;
  font-size: 13px;
  color: #64748b;
  line-height: 1.6;
}

.timeline-item.done .timeline-dot,
.timeline-item.current .timeline-dot {
  background: #16a34a;
}

.timeline-item.done .timeline-title,
.timeline-item.current .timeline-title {
  color: #166534;
}

.timeline-item.pending {
  opacity: 0.55;
}

.logistics-footer {
  margin-top: 16px;
  color: #64748b;
  font-size: 13px;
}

.detail-actions {
  margin-top: 20px;
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

@media (max-width: 768px) {
  .detail-card {
    padding: 18px;
  }

  .payment-panel,
  .payment-side,
  .section-header {
    align-items: flex-start;
  }

  .logistics-meta {
    grid-template-columns: 1fr;
  }
}
</style>
