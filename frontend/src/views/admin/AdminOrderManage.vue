<template>
  <div>
    <h2 class="page-title">订单管理</h2>

    <div class="toolbar">
      <el-select v-model="orderStatus" placeholder="订单状态" clearable style="width: 140px" @change="handleFilterChange">
        <el-option label="待付款" :value="0" />
        <el-option label="待发货" :value="1" />
        <el-option label="待收货" :value="2" />
        <el-option label="已完成" :value="3" />
        <el-option label="已取消" :value="4" />
      </el-select>
      <el-input
        v-model="keyword"
        placeholder="搜索订单号 / 商品标题"
        clearable
        style="width: 280px"
        @clear="handleFilterChange"
        @keyup.enter="handleFilterChange"
      />
      <el-button type="primary" @click="handleFilterChange">搜索</el-button>
    </div>

    <el-table :data="list" border stripe style="width: 100%; margin-top: 16px;">
      <el-table-column prop="orderNo" label="订单编号" min-width="220" show-overflow-tooltip />
      <el-table-column prop="productTitle" label="商品标题" min-width="180" show-overflow-tooltip />
      <el-table-column prop="buyerNickname" label="买家" width="120" show-overflow-tooltip />
      <el-table-column prop="sellerNickname" label="卖家" width="120" show-overflow-tooltip />
      <el-table-column label="订单状态" width="110">
        <template #default="{ row }">
          <el-tag :type="statusType(row.orderStatus)" size="small">{{ statusText(row.orderStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="price" label="金额" width="100">
        <template #default="{ row }">￥{{ formatPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column label="支付时间" width="170">
        <template #default="{ row }">{{ formatTime(row.payTime) }}</template>
      </el-table-column>
      <el-table-column label="发货时间" width="170">
        <template #default="{ row }">{{ formatTime(row.shipTime) }}</template>
      </el-table-column>
      <el-table-column label="收货时间" width="170">
        <template #default="{ row }">{{ formatTime(row.receiveTime) }}</template>
      </el-table-column>
      <el-table-column label="收货人" width="120">
        <template #default="{ row }">{{ row.receiverName || '-' }}</template>
      </el-table-column>
      <el-table-column label="收货电话" width="140">
        <template #default="{ row }">{{ row.receiverPhone || '-' }}</template>
      </el-table-column>
      <el-table-column label="收货地址" min-width="260" show-overflow-tooltip>
        <template #default="{ row }">{{ row.fullAddress || '-' }}</template>
      </el-table-column>
      <el-table-column label="下单时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button size="small" @click="goDetail(row.id)">查看详情</el-button>
          <el-button type="danger" size="small" link @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-pagination
      v-model:current-page="pageNum"
      :page-size="pageSize"
      :total="total"
      layout="total, prev, pager, next"
      style="margin-top: 16px; justify-content: flex-end;"
      @current-change="handlePageChange"
    />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '../../api'

const router = useRouter()
const list = ref([])
const keyword = ref('')
const orderStatus = ref(null)
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)

onMounted(loadData)

async function loadData() {
  try {
    const response = await adminApi.orderList({
      keyword: keyword.value.trim(),
      orderStatus: orderStatus.value,
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    list.value = response.data.list || []
    total.value = response.data.total || 0
  } catch (error) {
    console.error(error)
  }
}

function handleFilterChange() {
  pageNum.value = 1
  loadData()
}

function handlePageChange(page) {
  pageNum.value = page
  loadData()
}

function goDetail(id) {
  router.push(`/admin/orders/${id}`)
}

function statusText(status) {
  return {
    0: '待付款',
    1: '待发货',
    2: '待收货',
    3: '已完成',
    4: '已取消'
  }[status] || '未知'
}

function statusType(status) {
  return {
    0: 'warning',
    1: 'info',
    2: 'primary',
    3: 'success',
    4: 'danger'
  }[status] || 'info'
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') return '0.00'
  return Number(value).toFixed(2)
}

async function handleDelete(row) {
  try {
    await ElMessageBox.confirm('确定要删除该订单吗？删除后将无法恢复（逻辑删除）。', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await adminApi.orderDelete(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除订单失败:', error)
    }
  }
}
</script>

<style scoped>
.page-title {
  margin-bottom: 20px;
}

.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}
</style>
