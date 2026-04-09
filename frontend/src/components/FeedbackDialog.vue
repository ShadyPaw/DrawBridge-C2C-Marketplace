<template>
  <el-dialog
    v-model="dialogVisible"
    title="提交反馈"
    width="560px"
    destroy-on-close
    @closed="handleClosed"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="88px">
      <el-form-item label="反馈类型" prop="feedbackType">
        <el-select v-model="form.feedbackType" placeholder="请选择反馈类型" style="width: 100%">
          <el-option label="功能异常" :value="1" />
          <el-option label="交易问题" :value="2" />
          <el-option label="页面建议" :value="3" />
          <el-option label="其他" :value="4" />
        </el-select>
      </el-form-item>

      <el-form-item label="反馈内容" prop="content">
        <el-input
          v-model="form.content"
          type="textarea"
          :rows="5"
          maxlength="300"
          show-word-limit
          placeholder="请尽量描述清楚你遇到的问题或建议，方便管理员定位和处理。"
        />
      </el-form-item>

      <el-form-item label="联系方式">
        <el-input
          v-model="form.contact"
          maxlength="100"
          placeholder="选填，可填写手机号、邮箱或其他联系方式"
        />
      </el-form-item>

      <el-form-item label="反馈图片">
        <el-upload
          v-model:file-list="fileList"
          list-type="picture-card"
          accept=".jpg,.jpeg,.png,.webp"
          :limit="3"
          :http-request="uploadFeedbackImage"
          :before-upload="beforeImageUpload"
          :on-success="handleUploadSuccess"
          :on-error="handleUploadError"
          :on-remove="handleUploadRemove"
          :on-preview="handlePreview"
          :on-exceed="handleUploadExceed"
        >
          <el-icon><Plus /></el-icon>
        </el-upload>
        <div class="upload-tip">最多上传 3 张，支持 jpg / jpeg / png / webp，单张不超过 5MB。</div>
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="dialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="submitting" @click="handleSubmit">提交反馈</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="previewVisible" title="图片预览" width="720px">
    <img v-if="previewImageUrl" :src="previewImageUrl" alt="反馈图片预览" class="preview-image">
  </el-dialog>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { feedbackApi, fileApi } from '../api'

const props = defineProps({
  modelValue: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['update:modelValue', 'submitted'])

const route = useRoute()
const formRef = ref()
const fileList = ref([])
const submitting = ref(false)
const uploadingCount = ref(0)
const previewVisible = ref(false)
const previewImageUrl = ref('')

const form = reactive({
  feedbackType: null,
  content: '',
  contact: '',
  imageUrls: []
})

const dialogVisible = computed({
  get: () => props.modelValue,
  set: (value) => emit('update:modelValue', value)
})

const rules = {
  feedbackType: [{ required: true, message: '请选择反馈类型', trigger: 'change' }],
  content: [
    { required: true, message: '请输入反馈内容', trigger: 'blur' },
    { min: 10, max: 300, message: '反馈内容长度需控制在10到300字之间', trigger: 'blur' }
  ]
}

function beforeImageUpload(file) {
  const isAllowedType = ['image/jpeg', 'image/png', 'image/webp'].includes(file.type)
  if (!isAllowedType) {
    ElMessage.warning('仅支持上传 jpg、jpeg、png、webp 格式图片')
    return false
  }
  const isValidSize = file.size / 1024 / 1024 <= 5
  if (!isValidSize) {
    ElMessage.warning('单张图片大小不能超过 5MB')
    return false
  }
  return true
}

async function uploadFeedbackImage(option) {
  uploadingCount.value += 1
  try {
    const response = await fileApi.upload(option.file)
    option.onSuccess(response, option.file)
  } catch (error) {
    option.onError(error)
  } finally {
    uploadingCount.value = Math.max(0, uploadingCount.value - 1)
  }
}

function handleUploadSuccess(response) {
  if (response.code !== 200) {
    ElMessage.error(response.message || '上传失败')
    return
  }
  const imageUrl = response.data?.url
  if (imageUrl && !form.imageUrls.includes(imageUrl)) {
    form.imageUrls.push(imageUrl)
  }
}

function handleUploadError(error) {
  ElMessage.error(error?.message || '图片上传失败，请稍后重试')
}

function handleUploadRemove(file) {
  const imageUrl = file.response?.data?.url || file.url
  const index = form.imageUrls.indexOf(imageUrl)
  if (index > -1) {
    form.imageUrls.splice(index, 1)
  }
}

function handlePreview(file) {
  previewImageUrl.value = file.url || file.response?.data?.url || ''
  previewVisible.value = Boolean(previewImageUrl.value)
}

function handleUploadExceed() {
  ElMessage.warning('最多上传 3 张反馈图片')
}

async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return
  if (uploadingCount.value > 0) {
    ElMessage.warning('图片仍在上传中，请稍后再提交')
    return
  }

  submitting.value = true
  try {
    await feedbackApi.create({
      feedbackType: form.feedbackType,
      content: form.content,
      contact: form.contact,
      pagePath: route.fullPath,
      imageUrls: form.imageUrls
    })
    ElMessage.success('反馈已提交，请等待管理员处理')
    emit('submitted')
    dialogVisible.value = false
  } catch (error) {
    console.error('提交反馈失败:', error)
  } finally {
    submitting.value = false
  }
}

function handleClosed() {
  previewVisible.value = false
  previewImageUrl.value = ''
  fileList.value = []
  form.feedbackType = null
  form.content = ''
  form.contact = ''
  form.imageUrls = []
  formRef.value?.clearValidate()
}
</script>

<style scoped>
.upload-tip {
  font-size: 12px;
  color: #64748b;
  margin-top: 8px;
  line-height: 1.6;
}

.preview-image {
  width: 100%;
  border-radius: 12px;
  object-fit: contain;
}
</style>
