<template>
  <div>
    <div class="header-row">
      <h2>反馈管理</h2>
    </div>

    <div class="toolbar">
      <el-select v-model="filters.status" placeholder="处理状态" clearable style="width: 140px" @change="handleFilterChange">
        <el-option label="待处理" :value="0" />
        <el-option label="处理中" :value="1" />
        <el-option label="已处理" :value="2" />
        <el-option label="已关闭" :value="3" />
      </el-select>
      <el-select v-model="filters.feedbackType" placeholder="反馈类型" clearable style="width: 140px" @change="handleFilterChange">
        <el-option label="功能异常" :value="1" />
        <el-option label="交易问题" :value="2" />
        <el-option label="页面建议" :value="3" />
        <el-option label="其他" :value="4" />
      </el-select>
      <el-input
        v-model="filters.usernameKeyword"
        placeholder="搜索用户名"
        clearable
        style="width: 220px"
        @clear="handleFilterChange"
        @keyup.enter="handleFilterChange"
      />
      <el-button type="primary" @click="handleFilterChange">搜索</el-button>
    </div>

    <el-table :data="list" border stripe style="width: 100%; margin-top: 16px;">
      <el-table-column prop="id" label="反馈编号" width="100" />
      <el-table-column prop="username" label="用户名" width="140" show-overflow-tooltip />
      <el-table-column label="反馈类型" width="120">
        <template #default="{ row }">{{ feedbackTypeText(row.feedbackType) }}</template>
      </el-table-column>
      <el-table-column label="内容摘要" min-width="260" show-overflow-tooltip>
        <template #default="{ row }">{{ summarize(row.content) }}</template>
      </el-table-column>
      <el-table-column label="图片" width="100">
        <template #default="{ row }">
          <el-tag :type="row.imageUrlList?.length ? 'success' : 'info'" size="small">
            {{ row.imageUrlList?.length ? `有图(${row.imageUrlList.length})` : '无图' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="当前状态" width="110">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="提交时间" width="180">
        <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="140" fixed="right">
        <template #default="{ row }">
          <el-button size="small" @click="openDetail(row.id)">查看详情</el-button>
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

    <el-dialog v-model="detailVisible" title="反馈详情" width="860px">
      <div v-if="detail" class="detail-wrapper">
        <div class="detail-card">
          <div class="card-title">反馈信息</div>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="反馈编号">{{ detail.id }}</el-descriptions-item>
            <el-descriptions-item label="用户名">{{ detail.username || '-' }}</el-descriptions-item>
            <el-descriptions-item label="反馈类型">{{ feedbackTypeText(detail.feedbackType) }}</el-descriptions-item>
            <el-descriptions-item label="当前状态">
              <el-tag :type="statusTagType(detail.status)" size="small">{{ statusText(detail.status) }}</el-tag>
            </el-descriptions-item>
            <el-descriptions-item label="联系方式">{{ detail.contact || '-' }}</el-descriptions-item>
            <el-descriptions-item label="来源页面">{{ detail.pagePath || '-' }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ formatTime(detail.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="处理时间">{{ formatTime(detail.handleTime) }}</el-descriptions-item>
            <el-descriptions-item label="反馈内容" :span="2">{{ detail.content || '-' }}</el-descriptions-item>
          </el-descriptions>
        </div>

        <div class="detail-card">
          <div class="card-title">反馈图片</div>
          <div v-if="detail.imageUrlList?.length" class="image-list">
            <el-image
              v-for="imageUrl in detail.imageUrlList"
              :key="imageUrl"
              :src="imageUrl"
              :preview-src-list="detail.imageUrlList"
              fit="cover"
              class="feedback-image"
            />
          </div>
          <div v-else class="empty-text">未上传反馈图片</div>
        </div>

        <div class="detail-card">
          <div class="card-title">处理反馈</div>
          <el-form :model="handleForm" label-width="88px">
            <el-form-item label="处理状态">
              <el-select v-model="handleForm.status" style="width: 220px">
                <el-option label="待处理" :value="0" />
                <el-option label="处理中" :value="1" />
                <el-option label="已处理" :value="2" />
                <el-option label="已关闭" :value="3" />
              </el-select>
            </el-form-item>
            <el-form-item label="处理备注">
              <el-input
                v-model="handleForm.adminReply"
                type="textarea"
                :rows="4"
                maxlength="1000"
                show-word-limit
                placeholder="可填写处理过程、结果说明或后续跟进备注"
              />
            </el-form-item>
            <el-form-item label="处理人">
              <span>{{ detail.handlerUsername || '-' }}</span>
            </el-form-item>
          </el-form>
        </div>
      </div>

      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button type="primary" :loading="saving" @click="saveHandleResult">保存处理结果</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { adminApi } from '../../api'

const list = ref([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const detailVisible = ref(false)
const detail = ref(null)
const saving = ref(false)

const filters = reactive({
  status: null,
  feedbackType: null,
  usernameKeyword: ''
})

const handleForm = reactive({
  id: null,
  status: 0,
  adminReply: ''
})

onMounted(loadData)

async function loadData() {
  try {
    const response = await adminApi.feedbackList({
      status: filters.status,
      feedbackType: filters.feedbackType,
      usernameKeyword: filters.usernameKeyword.trim(),
      pageNum: pageNum.value,
      pageSize: pageSize.value
    })
    list.value = response.data.list || []
    total.value = response.data.total || 0
  } catch (error) {
    console.error('加载反馈列表失败:', error)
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

async function openDetail(id) {
  detailVisible.value = true
  try {
    const response = await adminApi.feedbackDetail(id)
    detail.value = response.data
    handleForm.id = detail.value.id
    handleForm.status = detail.value.status ?? 0
    handleForm.adminReply = detail.value.adminReply || ''
  } catch (error) {
    detailVisible.value = false
    console.error('加载反馈详情失败:', error)
  }
}

async function saveHandleResult() {
  if (!handleForm.id) return
  saving.value = true
  try {
    await adminApi.handleFeedback({
      id: handleForm.id,
      status: handleForm.status,
      adminReply: handleForm.adminReply
    })
    ElMessage.success('处理结果已保存')
    await openDetail(handleForm.id)
    loadData()
  } catch (error) {
    console.error('保存反馈处理结果失败:', error)
  } finally {
    saving.value = false
  }
}

function feedbackTypeText(type) {
  return {
    1: '功能异常',
    2: '交易问题',
    3: '页面建议',
    4: '其他'
  }[type] || '未知'
}

function statusText(status) {
  return {
    0: '待处理',
    1: '处理中',
    2: '已处理',
    3: '已关闭'
  }[status] || '未知'
}

function statusTagType(status) {
  return {
    0: 'warning',
    1: 'primary',
    2: 'success',
    3: 'info'
  }[status] || 'info'
}

function summarize(content) {
  if (!content) return '-'
  return content.length > 40 ? `${content.slice(0, 40)}...` : content
}

function formatTime(value) {
  return value ? new Date(value).toLocaleString('zh-CN') : '-'
}
</script>

<style scoped>
.header-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.toolbar {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.detail-wrapper {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-card {
  background: #f8fafc;
  border-radius: 14px;
  padding: 16px;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 16px;
}

.image-list {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.feedback-image {
  width: 120px;
  height: 120px;
  border-radius: 12px;
  overflow: hidden;
  border: 1px solid #e2e8f0;
}

.empty-text {
  color: #64748b;
}
</style>
