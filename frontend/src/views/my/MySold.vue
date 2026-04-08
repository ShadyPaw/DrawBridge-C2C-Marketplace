<template>
  <div class="sold-page">
    <div class="page-header">
      <div>
        <h2 class="page-title">我卖出的</h2>
        <p class="page-subtitle">待发货订单会在这里集中展示，方便你尽快完成履约。</p>
      </div>
    </div>

    <el-tabs v-model="activeTab" @tab-change="loadOrders" class="status-tabs">
      <el-tab-pane label="全部" name="all" />
      <el-tab-pane label="待发货" name="1" />
      <el-tab-pane label="退款处理中" name="5" />
      <el-tab-pane label="待收货" name="2" />
      <el-tab-pane label="已完成" name="3" />
    </el-tabs>

    <div v-if="orders.length === 0" class="empty-wrap">
      <el-empty description="暂时没有卖出订单" />
    </div>

    <div v-else class="order-list">
      <article
        v-for="order in orders"
        :key="order.id"
        class="order-card"
        :class="{ 'order-card--pending': order.orderStatus === 1, 'order-card--refunding': order.orderStatus === 5 }"
        @click="$router.push(`/order/${order.id}`)"
      >
        <div class="order-card__header">
          <div class="order-no">订单号：{{ order.orderNo }}</div>
          <el-tag :type="orderStatusTag(order.orderStatus)" effect="light" round>
            {{ orderStatusText(order.orderStatus) }}
          </el-tag>
        </div>

        <div class="order-card__body">
          <img :src="order.productCover || '/placeholder.png'" class="order-cover" :alt="order.productTitle" />

          <div class="order-main">
            <div class="product-title">{{ order.productTitle }}</div>
            <div class="order-price price">￥{{ formatPrice(order.price) }}</div>

            <div class="info-grid">
              <div class="info-item">
                <span class="info-label">买家</span>
                <strong>{{ order.buyerNickname || '-' }}</strong>
              </div>
              <div class="info-item">
                <span class="info-label">收货人</span>
                <strong>{{ receiverText(order) }}</strong>
              </div>
              <div class="info-item info-item--full">
                <span class="info-label">收货地址</span>
                <strong>{{ order.fullAddress || '-' }}</strong>
              </div>
              <div class="info-item">
                <span class="info-label">支付时间</span>
                <strong>{{ formatTime(order.payTime) || '-' }}</strong>
              </div>
              <div class="info-item">
                <span class="info-label">下单时间</span>
                <strong>{{ formatTime(order.createTime) || '-' }}</strong>
              </div>
            </div>
          </div>
        </div>

        <div v-if="order.orderStatus === 1" class="fulfillment-banner" @click.stop>
          <div>
            <div class="fulfillment-title">订单已支付，等待你发货</div>
            <div class="fulfillment-text">请核对收货信息后尽快发货，发货后买家会收到物流提醒。</div>
          </div>
          <el-button type="primary" size="large" round :loading="shippingId === order.id" @click="handleShip(order.id)">
            立即发货
          </el-button>
        </div>

        <div v-else-if="order.orderStatus === 5" class="fulfillment-banner fulfillment-banner--refund" @click.stop>
          <div>
            <div class="fulfillment-title fulfillment-title--refund">退款申请处理中</div>
            <div class="fulfillment-text fulfillment-text--refund">
              买家已提交退款申请，请尽快处理。退款原因：{{ order.refundReason || '未填写' }}
            </div>
            <div class="fulfillment-meta">申请时间：{{ formatTime(order.refundApplyTime) || '-' }}</div>
          </div>
          <div class="refund-actions">
            <el-button round :loading="refundingId === order.id" @click="handleRejectRefund(order.id)">拒绝退款</el-button>
            <el-button type="danger" size="large" round :loading="approvingId === order.id" @click="handleApproveRefund(order.id)">
              同意退款
            </el-button>
          </div>
        </div>

        <div v-else class="order-card__footer" @click.stop>
          <span class="footer-hint">
            {{ footerHint(order.orderStatus) }}
          </span>
          <el-button text type="primary" @click="$router.push(`/order/${order.id}`)">查看详情</el-button>
        </div>
      </article>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { orderApi } from '../../api'

const activeTab = ref('all')
const orders = ref([])
const shippingId = ref(null)
const approvingId = ref(null)
const refundingId = ref(null)

onMounted(loadOrders)

async function loadOrders() {
  try {
    const params = { pageNum: 1, pageSize: 50 }
    if (activeTab.value !== 'all') {
      params.orderStatus = Number(activeTab.value)
    }
    const res = await orderApi.sellerOrders(params)
    orders.value = res.data.list || []
  } catch (error) {
    console.error(error)
  }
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

function orderStatusTag(status) {
  return {
    0: 'warning',
    1: 'danger',
    2: 'primary',
    3: 'success',
    4: 'info',
    5: 'warning',
    6: 'success'
  }[status] || 'info'
}

function receiverText(order) {
  const name = order.receiverName || ''
  const phone = order.receiverPhone || ''
  return `${name} ${phone}`.trim() || '-'
}

function footerHint(status) {
  return {
    2: '你已完成发货，买家确认收货前可继续在订单详情页查看物流。',
    3: '该订单已经完成。',
    4: '该订单已取消。',
    5: '买家已申请退款，请尽快处理。',
    6: '该订单已退款，商品已经回到在售状态。'
  }[status] || '点击卡片可查看订单详情。'
}

async function handleShip(id) {
  try {
    await ElMessageBox.confirm('确认这笔订单已经准备妥当，并立即标记为发货吗？', '立即发货', {
      confirmButtonText: '确认发货',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }

  shippingId.value = id
  try {
    await orderApi.ship(id)
    window.dispatchEvent(new Event('message-unread-refresh'))
    ElMessage.success('发货成功')
    await loadOrders()
  } catch (error) {
    console.error(error)
  } finally {
    shippingId.value = null
  }
}

async function handleApproveRefund(id) {
  try {
    await ElMessageBox.confirm('确认同意这笔订单的退款申请吗？同意后订单会变为已退款，商品会重新回到在售状态。', '同意退款', {
      confirmButtonText: '确认同意',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return
  }

  approvingId.value = id
  try {
    await orderApi.approveRefund(id)
    window.dispatchEvent(new Event('message-unread-refresh'))
    ElMessage.success('退款已同意')
    await loadOrders()
  } catch (error) {
    console.error(error)
  } finally {
    approvingId.value = null
  }
}

async function handleRejectRefund(id) {
  let reason = ''
  try {
    const result = await ElMessageBox.prompt('可选填拒绝原因，买家会在订单详情里看到这段说明。', '拒绝退款', {
      inputPlaceholder: '例如：请先确认订单信息',
      confirmButtonText: '确认拒绝',
      cancelButtonText: '取消'
    })
    reason = (result.value || '').trim()
  } catch {
    return
  }

  refundingId.value = id
  try {
    await orderApi.rejectRefund(id, reason)
    window.dispatchEvent(new Event('message-unread-refresh'))
    ElMessage.success('已拒绝退款申请')
    await loadOrders()
  } catch (error) {
    console.error(error)
  } finally {
    refundingId.value = null
  }
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : ''
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') {
    return '0.00'
  }
  return Number(value).toFixed(2)
}
</script>

<style scoped>
.sold-page {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.page-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.page-title {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  color: #0f172a;
}

.page-subtitle {
  margin: 8px 0 0;
  color: #64748b;
  line-height: 1.7;
}

.status-tabs {
  margin-bottom: -2px;
}

.empty-wrap {
  padding: 28px 0;
}

.order-list {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.order-card {
  padding: 20px;
  border-radius: 22px;
  background: #fff;
  border: 1px solid rgba(15, 23, 42, 0.08);
  box-shadow: 0 12px 28px rgba(15, 23, 42, 0.04);
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.order-card:hover {
  transform: translateY(-1px);
  border-color: rgba(28, 28, 30, 0.12);
  box-shadow: 0 16px 36px rgba(15, 23, 42, 0.08);
}

.order-card--pending {
  border-color: rgba(220, 38, 38, 0.18);
  box-shadow: 0 18px 42px rgba(220, 38, 38, 0.08);
}

.order-card--refunding {
  border-color: rgba(245, 158, 11, 0.22);
  box-shadow: 0 18px 42px rgba(245, 158, 11, 0.09);
}

.order-card__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 16px;
}

.order-no {
  font-size: 13px;
  color: #64748b;
}

.order-card__body {
  display: flex;
  gap: 18px;
}

.order-cover {
  width: 96px;
  height: 96px;
  border-radius: 16px;
  object-fit: cover;
  flex-shrink: 0;
}

.order-main {
  flex: 1;
  min-width: 0;
}

.product-title {
  font-size: 17px;
  font-weight: 700;
  color: #111827;
  line-height: 1.5;
}

.order-price {
  margin-top: 8px;
  font-size: 18px;
}

.info-grid {
  margin-top: 16px;
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.info-item {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px 14px;
  border-radius: 14px;
  background: #f8fafc;
}

.info-item--full {
  grid-column: 1 / -1;
}

.info-label {
  font-size: 12px;
  color: #64748b;
}

.info-item strong {
  color: #0f172a;
  line-height: 1.6;
  word-break: break-word;
}

.fulfillment-banner {
  margin-top: 18px;
  padding: 18px 20px;
  border-radius: 18px;
  background: linear-gradient(135deg, #fff4f4 0%, #fffaf7 100%);
  border: 1px solid rgba(220, 38, 38, 0.16);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.fulfillment-title {
  font-size: 18px;
  font-weight: 700;
  color: #991b1b;
}

.fulfillment-text {
  margin-top: 6px;
  color: #7f1d1d;
  line-height: 1.7;
}

.fulfillment-banner--refund {
  background: linear-gradient(135deg, #fff8eb 0%, #fffef8 100%);
  border-color: rgba(245, 158, 11, 0.2);
}

.fulfillment-title--refund {
  color: #9a3412;
}

.fulfillment-text--refund {
  color: #9a3412;
}

.fulfillment-meta {
  margin-top: 8px;
  color: #92400e;
  font-size: 13px;
}

.refund-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.order-card__footer {
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid rgba(15, 23, 42, 0.08);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.footer-hint {
  color: #64748b;
  line-height: 1.7;
}

@media (max-width: 768px) {
  .order-card__body,
  .fulfillment-banner,
  .order-card__footer {
    flex-direction: column;
    align-items: flex-start;
  }

  .order-cover {
    width: 100%;
    height: 180px;
  }

  .info-grid {
    grid-template-columns: 1fr;
  }

  .info-item--full {
    grid-column: auto;
  }
}
</style>
