<template>
  <div class="risk-audit-page">
    <div class="toolbar card">
      <el-input v-model="requestId" placeholder="按 requestId 搜索" clearable style="width: 320px" @keyup.enter="handleSearch" />
      <el-button type="primary" @click="handleSearch">查询</el-button>
    </div>

    <div class="card">
      <el-table :data="list" border>
        <el-table-column prop="requestId" label="Request ID" min-width="220" />
        <el-table-column prop="userId" label="用户ID" width="100" />
        <el-table-column label="风险等级" width="120">
          <template #default="{ row }">
            <el-tag :style="riskTagStyle(row.riskLevel)">{{ row.riskLevel || 'Unknown' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="afterScore" label="最终合规分" width="120" />
        <el-table-column prop="remark" label="说明" min-width="220" show-overflow-tooltip />
        <el-table-column label="核心特征" min-width="280">
          <template #default="{ row }">
            <div class="feature-box">
              <div>main: {{ parseFeatures(row.riskFeatures).main || '-' }}</div>
              <div>sub: {{ parseFeatures(row.riskFeatures).sub || '-' }}</div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" min-width="170">
          <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :current-page="pageNum"
          :page-size="pageSize"
          @current-change="handlePageChange"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { resolveCreditLevel } from '../../utils/creditLevel'
import { adminApi } from '../../api'

const requestId = ref('')
const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)

onMounted(loadData)

async function loadData() {
  const response = await adminApi.riskAuditList({
    requestId: requestId.value,
    pageNum: pageNum.value,
    pageSize: pageSize.value
  })
  list.value = response.data.list || []
  total.value = response.data.total || 0
}

function handleSearch() {
  pageNum.value = 1
  loadData()
}

function handlePageChange(page) {
  pageNum.value = page
  loadData()
}

function parseFeatures(value) {
  if (!value) return {}
  try {
    return JSON.parse(value)
  } catch (error) {
    return {}
  }
}

function riskTagStyle(level) {
  const normalizedLevel = String(level || '').toUpperCase()
  const fakeScore = normalizedLevel === 'LOW' ? 90 : normalizedLevel === 'MEDIUM' ? 70 : 40
  const ui = resolveCreditLevel(fakeScore)
  return {
    color: ui.color,
    backgroundColor: ui.bgColor,
    borderColor: ui.borderColor
  }
}

function formatTime(time) {
  if (!time) return '-'
  return new Date(time).toLocaleString('zh-CN')
}
</script>

<style scoped>
.risk-audit-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.toolbar {
  display: flex;
  gap: 12px;
  align-items: center;
}

.card {
  background: #fff;
  border-radius: 14px;
  padding: 16px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.06);
}

.feature-box {
  line-height: 1.6;
  color: #475569;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
