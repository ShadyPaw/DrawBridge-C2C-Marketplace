<template>
  <div class="detail-page" v-if="order">
    <div class="page-header">
      <div>
        <h2 class="page-title">订单详情</h2>
        <p class="page-subtitle">后台只读视图，聚合订单、履约、物流和最终交易风控摘要。</p>
      </div>
      <div class="page-actions">
        <el-button @click="router.push('/admin/orders')">返回列表</el-button>
      </div>
    </div>

    <div class="section-card">
      <div class="section-title">基础信息</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="订单号">{{ order.orderNo || '-' }}</el-descriptions-item>
        <el-descriptions-item label="商品标题">{{ order.productTitle || '-' }}</el-descriptions-item>
        <el-descriptions-item label="买家昵称">{{ order.buyerNickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="卖家昵称">{{ order.sellerNickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="价格">￥{{ formatPrice(order.price) }}</el-descriptions-item>
        <el-descriptions-item label="订单状态">
          <el-tag :type="orderStatusType(order.orderStatus)" size="small">{{ orderStatusText(order.orderStatus) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="商品状态">
          <el-tag :type="productStatusType(order.productStatus)" size="small">{{ productStatusText(order.productStatus) }}</el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="下单时间">{{ formatTime(order.createTime) }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <div class="section-card">
      <div class="section-title">履约信息</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="支付时间">{{ formatTime(order.payTime) }}</el-descriptions-item>
        <el-descriptions-item label="发货时间">{{ formatTime(order.shipTime) }}</el-descriptions-item>
        <el-descriptions-item label="收货时间">{{ formatTime(order.receiveTime) }}</el-descriptions-item>
        <el-descriptions-item label="收货人">{{ order.receiverName || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货电话">{{ order.receiverPhone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="收货地址">{{ order.fullAddress || '-' }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <div class="section-card">
      <div class="section-title">物流摘要</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="是否存在物流">{{ hasLogistics ? '是' : '否' }}</el-descriptions-item>
        <el-descriptions-item label="当前物流阶段">{{ logisticsStageText }}</el-descriptions-item>
        <el-descriptions-item label="物流状态文案">{{ logisticsStatusText }}</el-descriptions-item>
        <el-descriptions-item label="最近推进时间">{{ formatTime(order.logisticsSummary?.lastAdvancedAt) }}</el-descriptions-item>
        <el-descriptions-item label="物流公司">{{ visibleCarrierName }}</el-descriptions-item>
        <el-descriptions-item label="运单号">{{ visibleTrackingNo }}</el-descriptions-item>
      </el-descriptions>
      <div v-if="!order.shipTime" class="hint-text">
        当前订单仍处于待发货阶段，物流公司与运单号按现有规则继续隐藏。
      </div>
    </div>

    <div class="section-card">
      <div class="section-title">风控摘要</div>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="是否存在最终交易风险事件">
          <el-tag :type="order.riskSummary?.hasFinalRiskEvent ? 'success' : 'info'" size="small">
            {{ order.riskSummary?.hasFinalRiskEvent ? '是' : '否' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="最终合规分">{{ order.riskSummary?.finalComplianceScore ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="riskAction">
          <el-tag :type="riskActionType(order.riskSummary?.riskAction)" size="small">
            {{ order.riskSummary?.riskAction || '-' }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="riskReasonCode">{{ order.riskSummary?.riskReasonCode || '-' }}</el-descriptions-item>
        <el-descriptions-item label="riskReasonText" :span="2">{{ order.riskSummary?.riskReasonText || '-' }}</el-descriptions-item>
      </el-descriptions>
    </div>
  </div>

  <div v-else class="detail-page">
    <div class="section-card empty-card">
      <div class="section-title">订单详情暂不可用</div>
      <p class="page-subtitle">{{ pageError || '订单详情加载失败，请稍后重试。' }}</p>
      <div class="page-actions">
        <el-button type="primary" @click="loadDetail">重新加载</el-button>
        <el-button @click="router.push('/admin/orders')">返回列表</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { adminApi } from '../../api'

const route = useRoute()
const router = useRouter()
const order = ref(null)
const pageError = ref('')

onMounted(loadDetail)
watch(() => route.params.id, loadDetail)

async function loadDetail() {
  pageError.value = ''
  try {
    const response = await adminApi.orderDetail(route.params.id)
    order.value = response.data
  } catch (error) {
    console.error(error)
    order.value = null
    pageError.value = error.response?.data?.message || error.message || '订单详情加载失败'
  }
}

const hasLogistics = computed(() => Boolean(order.value?.logisticsSummary?.exists))
const logisticsStageText = computed(() => {
  const stage = order.value?.logisticsSummary?.logisticsStage
  return {
    0: '阶段 0 / 运单已生成',
    1: '阶段 1 / 等待揽收',
    2: '阶段 2 / 包裹已揽收',
    3: '阶段 3 / 运输中',
    4: '阶段 4 / 到达目的地城市',
    5: '阶段 5 / 派送中',
    6: '阶段 6 / 已送达，等待确认收货'
  }[stage] || '-'
})

const logisticsStatusText = computed(() => {
  const stage = order.value?.logisticsSummary?.logisticsStage
  return {
    0: '运单已生成',
    1: '等待揽收',
    2: '包裹已揽收',
    3: '运输中',
    4: '到达目的地城市',
    5: '派送中',
    6: '已送达，等待确认收货'
  }[stage] || '-'
})

const visibleCarrierName = computed(() => {
  if (!hasLogistics.value) return '-'
  return order.value?.shipTime ? order.value?.logisticsSummary?.carrierName || '-' : '未发货前隐藏'
})

const visibleTrackingNo = computed(() => {
  if (!hasLogistics.value) return '-'
  return order.value?.shipTime ? order.value?.logisticsSummary?.trackingNo || '-' : '未发货前隐藏'
})

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') return '0.00'
  return Number(value).toFixed(2)
}

function orderStatusText(status) {
  return {
    0: '待付款',
    1: '待发货',
    2: '待收货',
    3: '已完成',
    4: '已取消'
  }[status] || '未知'
}

function orderStatusType(status) {
  return {
    0: 'warning',
    1: 'info',
    2: 'primary',
    3: 'success',
    4: 'danger'
  }[status] || 'info'
}

function productStatusText(status) {
  return {
    1: '在售',
    2: '已下架',
    3: '已售出'
  }[status] || '未知'
}

function productStatusType(status) {
  return {
    1: 'success',
    2: 'warning',
    3: 'danger'
  }[status] || 'info'
}

function riskActionType(action) {
  return {
    PASS: 'success',
    CONFIRM: 'warning',
    BLOCK: 'danger'
  }[action] || 'info'
}
</script>

<style scoped>
.detail-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 16px;
}

.page-title {
  margin: 0;
}

.page-subtitle {
  margin: 8px 0 0;
  color: #64748b;
  line-height: 1.7;
}

.page-actions {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.section-card {
  background: #fff;
  border-radius: 14px;
  padding: 16px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.06);
}

.section-title {
  margin-bottom: 16px;
  font-size: 16px;
  font-weight: 600;
}

.hint-text {
  margin-top: 12px;
  color: #64748b;
  line-height: 1.7;
}

.empty-card {
  text-align: center;
}
</style>
