<template>
  <div>
    <h2 class="page-title">商品审核</h2>

    <div class="toolbar">
      <el-select v-model="auditStatus" placeholder="审核状态" clearable style="width: 140px" @change="handleFilterChange">
        <el-option label="待审核" :value="0" />
        <el-option label="已通过" :value="1" />
        <el-option label="已拒绝" :value="2" />
      </el-select>
      <el-input
        v-model="keyword"
        placeholder="搜索商品标题"
        clearable
        style="width: 250px"
        @clear="handleFilterChange"
        @keyup.enter="handleFilterChange"
      />
      <el-button type="primary" @click="handleFilterChange">搜索</el-button>
    </div>

    <el-table :data="list" border stripe style="width: 100%; margin-top: 16px;">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" min-width="220" show-overflow-tooltip />
      <el-table-column prop="price" label="价格" width="100">
        <template #default="{ row }">￥{{ formatPrice(row.price) }}</template>
      </el-table-column>
      <el-table-column prop="sellerNickname" label="发布者" width="120" show-overflow-tooltip />
      <el-table-column label="审核状态" width="100">
        <template #default="{ row }">
          <el-tag :type="auditType(row.auditStatus)" size="small">{{ auditText(row.auditStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="商品状态" width="100">
        <template #default="{ row }">
          <el-tag :type="productStatusType(row.productStatus)" size="small">{{ productStatusText(row.productStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="发布时间" width="170">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="220">
        <template #default="{ row }">
          <template v-if="row.auditStatus === 0">
            <el-button size="small" type="success" @click="audit(row.id, 1)">通过</el-button>
            <el-button size="small" type="danger" @click="rejectDialog(row.id)">拒绝</el-button>
          </template>
          <el-button size="small" @click="$router.push(`/product/${row.id}`)">查看</el-button>
          <el-button size="small" type="danger" link @click="handleDelete(row.id)">删除</el-button>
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
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi } from '../../api'

const list = ref([])
const keyword = ref('')
const auditStatus = ref(null)
const pageNum = ref(1)
const pageSize = ref(10)
const total = ref(0)

onMounted(loadData)

async function loadData() {
  try {
    const response = await adminApi.productList({
      keyword: keyword.value.trim(),
      auditStatus: auditStatus.value,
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

function auditText(status) {
  return {
    0: '待审核',
    1: '已通过',
    2: '已拒绝'
  }[status] || '未知'
}

function auditType(status) {
  return {
    0: 'warning',
    1: 'success',
    2: 'danger'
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

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
}

function formatPrice(value) {
  if (value === null || value === undefined || value === '') return '0.00'
  return Number(value).toFixed(2)
}

async function audit(id, status) {
  try {
    await adminApi.auditProduct(id, { auditStatus: status, auditRemark: '' })
    ElMessage.success(status === 1 ? '审核通过' : '审核完成')
    loadData()
  } catch (error) {
    console.error(error)
  }
}

async function rejectDialog(id) {
  const { value } = await ElMessageBox.prompt('请输入拒绝原因', '审核拒绝').catch(() => ({ value: null }))
  if (value === null) return

  try {
    await adminApi.auditProduct(id, { auditStatus: 2, auditRemark: value })
    ElMessage.success('已拒绝')
    loadData()
  } catch (error) {
    console.error(error)
  }
}

async function handleDelete(id) {
  try {
    await ElMessageBox.confirm('确定要删除该商品吗？删除后将无法恢复（逻辑删除）。', '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await adminApi.deleteProduct(id)
    ElMessage.success('商品删除成功')
    loadData()
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除商品失败:', error)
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
