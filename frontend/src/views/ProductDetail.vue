<template>
  <div v-if="product" class="detail-page container">
    <div class="detail-card">
      <div class="gallery">
        <img class="main-image" :src="currentImage" :alt="product.title">
        <div v-if="product.images?.length > 1" class="thumb-list">
          <button
            v-for="(img, index) in product.images"
            :key="img.id || index"
            type="button"
            class="thumb"
            :class="{ active: currentIndex === index }"
            @click="currentIndex = index"
          >
            <img :src="img.imageUrl" :alt="product.title">
          </button>
        </div>
      </div>

      <div class="content">
        <h1 class="title">{{ product.title }}</h1>
        <div class="price-row">
          <span class="price">￥{{ product.price }}</span>
          <span v-if="product.originalPrice" class="origin-price">￥{{ product.originalPrice }}</span>
        </div>

        <div class="tag-row">
          <el-tag size="small" :type="qualityType">{{ qualityText }}</el-tag>
          <el-tag size="small" type="info">{{ tradeModeText }}</el-tag>
          <el-tag v-if="product.location" size="small" type="info">{{ product.location }}</el-tag>
          <el-tag v-if="!isOwner && hasExistingActiveOrder" size="small" type="warning">已下单</el-tag>
          <el-tag v-if="!isOwner && product.productStatus !== 1" size="small" :type="productStatusTagType">{{ productStatusText }}</el-tag>
        </div>

        <div class="section">
          <div class="section-title">商品描述</div>
          <p class="desc">{{ product.description || '暂无描述' }}</p>
        </div>

        <div class="seller-card" @click="goSellerProfile">
          <el-avatar :size="48" :src="product.sellerAvatar || undefined">
            {{ product.sellerNickname?.charAt(0) }}
          </el-avatar>
          <div class="seller-meta">
            <div class="seller-name">{{ product.sellerNickname || '卖家' }}</div>
            <span :class="['credit-badge', sellerCreditInfo.className]">公开信用等级：{{ sellerCreditInfo.text }}</span>
            <span class="credit-hint">{{ publicCreditHint }}</span>
          </div>
        </div>

        <div class="action-row">
          <el-button round @click="toggleFavorite">{{ isFavorited ? '已收藏' : '收藏' }}</el-button>
          <el-button v-if="!isOwner" round @click="goChat">联系卖家</el-button>
          <el-button
            v-if="!isOwner"
            type="primary"
            round
            class="buy-btn"
            :disabled="purchaseDisabled"
            @click="buyNow"
          >
            {{ purchaseButtonText }}
          </el-button>
        </div>

        <div v-if="!isOwner && (hasExistingActiveOrder || product.productStatus !== 1)" class="status-tip">
          {{ productStatusTip }}
        </div>

        <div v-if="!isOwner" class="report-row">
          <el-button link @click="showReportDialog = true">举报该商品</el-button>
        </div>
      </div>
    </div>

    <div class="comment-card">
      <div class="section-title">商品留言</div>
      <div v-if="userStore.isLoggedIn" class="comment-editor">
        <el-input v-model="newMessage" type="textarea" :rows="2" resize="none" placeholder="说点什么..." />
        <el-button type="primary" @click="sendMessage" :disabled="!newMessage.trim()">发送</el-button>
      </div>
      <div v-else class="comment-tip">
        <router-link to="/login">登录</router-link> 后可参与留言。
      </div>

      <div v-if="messages.length === 0" class="empty-state">暂无留言</div>
      <div v-else class="comment-list">
        <div v-for="msg in messages" :key="msg.id" class="comment-item">
          <el-avatar :size="36" :src="msg.userAvatar || undefined">{{ msg.userNickname?.charAt(0) }}</el-avatar>
          <div class="comment-body">
            <div class="comment-head">
              <span class="comment-name">{{ msg.userNickname }}</span>
              <span class="comment-time">{{ formatTime(msg.createTime) }}</span>
            </div>
            <div class="comment-text">{{ msg.content }}</div>
          </div>
        </div>
      </div>
    </div>

    <el-dialog v-model="showAddressDialog" title="新增收货地址" width="500px">
      <el-form ref="addrFormRef" :model="addrForm" :rules="addrRules" label-width="88px">
        <el-form-item label="收货人" prop="receiverName"><el-input v-model="addrForm.receiverName" /></el-form-item>
        <el-form-item label="联系电话" prop="receiverPhone"><el-input v-model="addrForm.receiverPhone" /></el-form-item>
        <el-form-item label="省份" prop="province"><el-input v-model="addrForm.province" /></el-form-item>
        <el-form-item label="城市" prop="city"><el-input v-model="addrForm.city" /></el-form-item>
        <el-form-item label="区县"><el-input v-model="addrForm.district" /></el-form-item>
        <el-form-item label="详细地址" prop="detailAddress"><el-input v-model="addrForm.detailAddress" type="textarea" :rows="2" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAddressDialog = false">取消</el-button>
        <el-button type="primary" :loading="savingAddr" @click="saveNewAddress">保存并使用</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="showReportDialog" title="举报商品" width="460px">
      <el-form label-position="top">
        <el-form-item label="举报原因">
          <el-select v-model="reportForm.reasonType" placeholder="请选择原因" style="width:100%;">
            <el-option label="违禁物品" :value="1" />
            <el-option label="虚假信息或诈骗" :value="2" />
            <el-option label="出售假货" :value="3" />
            <el-option label="骚扰或不当言论" :value="4" />
            <el-option label="其他" :value="5" />
          </el-select>
        </el-form-item>
        <el-form-item label="补充说明">
          <el-input v-model="reportForm.reasonDetail" type="textarea" :rows="3" placeholder="可补充细节" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showReportDialog = false">取消</el-button>
        <el-button type="primary" :loading="submittingReport" @click="submitReport">提交举报</el-button>
      </template>
    </el-dialog>
  </div>

  <div v-else class="detail-page container">
    <div class="comment-card detail-error-card">
      <div class="section-title">商品信息暂时不可用</div>
      <p class="desc">{{ pageError || '页面加载失败，请稍后重试。' }}</p>
      <div class="action-row">
        <el-button type="primary" round @click="reloadPage">重新加载</el-button>
        <el-button round @click="router.push('/')">返回首页</el-button>
      </div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '../stores/user'
import { addressApi, favoriteApi, messageApi, orderApi, productApi, reportApi, transactionApi } from '../api'
import { PUBLIC_CREDIT_HINT, resolveUserCreditLevel } from '../utils/creditLevel'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const product = ref(null)
const messages = ref([])
const newMessage = ref('')
const isFavorited = ref(false)
const currentIndex = ref(0)
const showReportDialog = ref(false)
const showAddressDialog = ref(false)
const buying = ref(false)
const savingAddr = ref(false)
const submittingReport = ref(false)
const selectedAddressId = ref(null)
const orderRemark = ref('')
const addresses = ref([])
const existingActiveOrder = ref(null)
const addrFormRef = ref()
const pageError = ref('')

const addrForm = reactive({
  receiverName: '',
  receiverPhone: '',
  province: '',
  city: '',
  district: '',
  detailAddress: '',
  isDefault: 0
})

const reportForm = reactive({
  reasonType: null,
  reasonDetail: ''
})

const addrRules = {
  receiverName: [{ required: true, message: '请输入收货人姓名', trigger: 'blur' }],
  receiverPhone: [
    { required: true, message: '请输入联系电话', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }
  ],
  province: [{ required: true, message: '请输入省份', trigger: 'blur' }],
  city: [{ required: true, message: '请输入城市', trigger: 'blur' }],
  detailAddress: [{ required: true, message: '请输入详细地址', trigger: 'blur' }]
}

const qualityMap = { 1: '全新', 2: '几乎全新', 3: '轻微使用', 4: '明显使用', 5: '其他' }
const tradeModeMap = { 1: '邮寄', 2: '自提/面交', 3: '邮寄/自提均可' }
const publicCreditHint = PUBLIC_CREDIT_HINT
const riskReasonTextMap = {
  REAL_NAME_REQUIRED: '请先完成实名认证后，再继续提交订单。',
  NEW_ACCOUNT: '为保障交易安全，当前交易信息暂未通过平台校验，本次下单暂不能继续。',
  LOW_HISTORY: '为保障交易安全，当前交易信息暂未通过平台校验，本次下单暂不能继续。',
  MID_RISK_AMOUNT_LIMIT: '本次交易金额较高，平台暂未通过此次下单，请核对交易信息后稍后再试。',
  HIGH_RISK_BUYER: '为保障交易安全，当前交易信息暂未通过平台校验，本次下单暂不能继续。',
  HIGH_RISK_SELLER: '该商品的卖家或交易信息存在一定风险，请仔细核对后谨慎继续。',
  HIGH_AMOUNT: '本次交易金额较高，请先确认商品信息、卖家信息与交付方式，再谨慎继续。'
}

const currentImage = computed(() => {
  if (!product.value) return ''
  if (!product.value.images?.length) return product.value.coverImage || ''
  return product.value.images[currentIndex.value]?.imageUrl || product.value.coverImage || ''
})

const isOwner = computed(() => !!userStore.userId && product.value?.userId === userStore.userId)
const hasExistingActiveOrder = computed(() => !!existingActiveOrder.value?.id)
const qualityText = computed(() => qualityMap[product.value?.quality] || '其他')
const qualityType = computed(() => (product.value?.quality <= 2 ? 'success' : 'info'))
const tradeModeText = computed(() => tradeModeMap[product.value?.tradeMode] || '邮寄')
const sellerCreditScore = computed(() => Number(product.value?.sellerCreditScore ?? 0))
const sellerCreditInfo = computed(() => resolveUserCreditLevel(sellerCreditScore.value))
const productStatusText = computed(() => {
  return {
    2: '已下架',
    3: '已售出'
  }[product.value?.productStatus] || ''
})
const productStatusTagType = computed(() => (product.value?.productStatus === 3 ? 'danger' : 'warning'))
const purchaseButtonText = computed(() => {
  if (hasExistingActiveOrder.value) {
    return existingActiveOrder.value?.orderStatus === 0 ? '继续支付' : '查看订单'
  }
  return {
    1: '立即购买',
    2: '已下架',
    3: '已售出'
  }[product.value?.productStatus] || '立即购买'
})
const purchaseDisabled = computed(() => !hasExistingActiveOrder.value && product.value?.productStatus !== 1)
const productStatusTip = computed(() => {
  if (hasExistingActiveOrder.value) {
    return existingActiveOrder.value?.orderStatus === 0
      ? '你已创建该商品的待支付订单，请先完成支付或返回订单详情继续处理。'
      : '你已创建该商品的进行中订单，可前往订单详情继续处理。'
  }
  return {
    2: '该商品当前已下架，暂时无法购买。',
    3: '该商品已完成支付并标记为已售出，无法再购买。'
  }[product.value?.productStatus] || ''
})

onMounted(async () => {
  await initializePage()
})

async function initializePage() {
  pageError.value = ''
  try {
    await loadProduct()
    await loadExistingActiveOrder()
    await loadMessages()
  } catch (error) {
    console.error(error)
    pageError.value = error.response?.data?.message || '商品详情加载失败，请稍后重试。'
  }
}

async function loadProduct() {
  const response = await productApi.detail(route.params.id)
  product.value = response.data
  if (userStore.isLoggedIn) {
    const favoriteResponse = await favoriteApi.check(route.params.id)
    isFavorited.value = favoriteResponse.data.isFavorited
  }
}

async function loadExistingActiveOrder() {
  existingActiveOrder.value = null
  if (!userStore.isLoggedIn || isOwner.value || !product.value?.id) return
  try {
    const response = await orderApi.buyerOrders({ pageNum: 1, pageSize: 100 })
    const orderList = response.data?.list || []
    existingActiveOrder.value = orderList.find(item =>
      item.productId === product.value.id && [0, 1, 2, 5].includes(item.orderStatus)
    ) || null
  } catch (error) {
    console.error(error)
  }
}

async function loadMessages() {
  try {
    const response = await messageApi.getByProduct(route.params.id)
    messages.value = response.data || []
  } catch (error) {
    console.error(error)
    messages.value = []
  }
}

async function sendMessage() {
  if (!newMessage.value.trim()) return
  await messageApi.send({ productId: Number(route.params.id), content: newMessage.value, parentId: 0 })
  newMessage.value = ''
  await loadMessages()
  ElMessage.success('留言成功')
}

async function toggleFavorite() {
  if (!userStore.isLoggedIn) {
    router.push('/login')
    return
  }
  const response = await favoriteApi.toggle(route.params.id)
  isFavorited.value = response.data.isFavorited
}

function goSellerProfile() {
  if (!product.value?.userId) return
  router.push(`/user/${product.value.userId}`)
}

function goChat() {
  if (!userStore.isLoggedIn) {
    router.push('/login')
    return
  }
  router.push({ path: '/chat', query: { userId: product.value.userId, productId: product.value.id } })
}

async function buyNow() {
  if (buying.value) return

  if (!userStore.isLoggedIn) {
    router.push('/login')
    return
  }

  if (hasExistingActiveOrder.value) {
    router.push(`/order/${existingActiveOrder.value.id}`)
    return
  }

  const response = await addressApi.list()
  addresses.value = response.data || []
  if (addresses.value.length > 0) {
    const defaultAddress = addresses.value.find(item => item.isDefault === 1)
    selectedAddressId.value = defaultAddress ? defaultAddress.id : addresses.value[0].id
  }

  if (!selectedAddressId.value) {
    showAddressDialog.value = true
    ElMessage.warning('请先新增收货地址')
    return
  }

  await confirmBuy()
}

async function confirmBuy() {
  if (buying.value) return

  buying.value = true
  try {
    try {
      const response = await submitCreateOrder(false)
      const order = resolveCreatedOrder(response)
      if (!order?.id) {
        throw new Error('未获取到订单信息')
      }
      existingActiveOrder.value = order
      ElMessage.success('下单成功，请完成支付')
      router.push(`/order/${order.id}`)
      return
    } catch (error) {
      const responseData = error.response?.data || {}
      if (responseData.requestId) {
        console.debug('[transaction-create-order]', responseData.requestId, responseData)
      }
      if (error.response?.status === 403) {
        await ElMessageBox.alert(
          resolveRiskReasonText(responseData, '为保障交易安全，当前交易暂无法继续，请核对交易信息后稍后再试。'),
          '交易提示',
          {
            confirmButtonText: '我知道了',
            customClass: 'trade-risk-dialog'
          }
        )
        return
      }
      if (error.response?.status === 409) {
        try {
          await ElMessageBox.confirm(
            resolveRiskReasonText(responseData, '该商品的交易信息需要进一步确认，请核对商品、卖家与交付方式后谨慎继续。'),
            '交易风险提醒',
            {
              confirmButtonText: '继续下单',
              cancelButtonText: '暂不继续',
              customClass: 'trade-risk-dialog'
            }
          )
          const response = await submitCreateOrder(true)
          const order = resolveCreatedOrder(response)
          if (!order?.id) {
            throw new Error('未获取到订单信息')
          }
          existingActiveOrder.value = order
          ElMessage.success('下单成功，请完成支付')
          router.push(`/order/${order.id}`)
          return
        } catch (cancelError) {
          if (cancelError === 'cancel' || cancelError === 'close' || cancelError === 'esc') {
            return
          }
          throw cancelError
        }
      }
      throw error
    }
  } catch (error) {
    if (error.response?.status !== 403 && error.response?.status !== 409) {
      if (isDuplicateOrderError(error)) {
        await loadExistingActiveOrder()
        if (existingActiveOrder.value?.id) {
          router.push(`/order/${existingActiveOrder.value.id}`)
          return
        }
      }
      ElMessage.error(error.response?.data?.message || error.message || '服务繁忙，请稍后重试')
    }
  } finally {
    buying.value = false
  }
}

function submitCreateOrder(riskConfirmed) {
  return transactionApi.createOrder({
    productId: product.value.id,
    addressId: selectedAddressId.value,
    remark: orderRemark.value,
    riskConfirmed
  })
}

function resolveCreatedOrder(response) {
  if (!response) return null
  return response.order || response.data?.order || null
}

function resolveRiskReasonText(responseData, fallbackText) {
  if (responseData?.riskReasonCode && riskReasonTextMap[responseData.riskReasonCode]) {
    return riskReasonTextMap[responseData.riskReasonCode]
  }
  if (responseData?.riskReasonText) {
    return responseData.riskReasonText
  }
  return fallbackText
}

function isDuplicateOrderError(error) {
  const message = error.response?.data?.message || error.message || ''
  return typeof message === 'string' && message.includes('待处理订单')
}

async function saveNewAddress() {
  const valid = await addrFormRef.value.validate().catch(() => false)
  if (!valid) return
  savingAddr.value = true
  try {
    const response = await addressApi.add(addrForm)
    const listResponse = await addressApi.list()
    addresses.value = listResponse.data || []
    selectedAddressId.value = response.data?.id || addresses.value[0]?.id || null
    showAddressDialog.value = false
    ElMessage.success('地址已保存')
  } finally {
    savingAddr.value = false
  }
}

async function submitReport() {
  if (!reportForm.reasonType) {
    ElMessage.warning('请选择举报原因')
    return
  }
  submittingReport.value = true
  try {
    await reportApi.submit({
      reportType: 1,
      targetType: 1,
      targetId: product.value.id,
      reasonType: reportForm.reasonType,
      reasonDetail: reportForm.reasonDetail
    })
    ElMessage.success('举报已提交')
    showReportDialog.value = false
    reportForm.reasonType = null
    reportForm.reasonDetail = ''
  } finally {
    submittingReport.value = false
  }
}

function formatTime(time) {
  if (!time) return '-'
  return new Date(time).toLocaleString('zh-CN')
}

function reloadPage() {
  initializePage()
}
</script>
<style scoped>
.detail-page {
  padding: 24px 20px 40px;
}

.detail-card,
.comment-card {
  background: #fff;
  border-radius: 20px;
  box-shadow: 0 8px 24px rgba(15, 23, 42, 0.06);
}

.detail-card {
  display: grid;
  grid-template-columns: 420px 1fr;
  gap: 28px;
  padding: 24px;
}

.gallery {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.main-image {
  width: 100%;
  aspect-ratio: 1;
  object-fit: cover;
  border-radius: 16px;
  background: #f5f7fa;
}

.thumb-list {
  display: flex;
  gap: 8px;
  overflow-x: auto;
}

.thumb {
  width: 72px;
  height: 72px;
  border: 2px solid transparent;
  border-radius: 12px;
  padding: 0;
  background: transparent;
  cursor: pointer;
  overflow: hidden;
}

.thumb.active {
  border-color: var(--primary-color);
}

.thumb img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.content {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.title {
  font-size: 28px;
  line-height: 1.4;
  margin: 0;
}

.price-row {
  display: flex;
  align-items: baseline;
  gap: 10px;
}

.price {
  font-size: 32px;
  color: #e11d48;
  font-weight: 700;
}

.origin-price {
  color: #94a3b8;
  text-decoration: line-through;
}

.tag-row,
.action-row {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.section-title {
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
  margin-bottom: 10px;
}

.desc {
  margin: 0;
  color: #475569;
  line-height: 1.8;
  white-space: pre-wrap;
}

.seller-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border-radius: 16px;
  background: #f8fafc;
  cursor: pointer;
}

.seller-meta {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.credit-hint {
  font-size: 12px;
  color: #64748b;
  line-height: 1.6;
}

.seller-name {
  font-weight: 700;
}

.credit-badge {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  padding: 0 14px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 700;
  border: 1px solid transparent;
}

.credit-badge--safe {
  color: #1f7a35;
  background: #edf9f0;
  border-color: #b7e4c1;
}

.credit-badge--medium {
  color: #9a6700;
  background: #fff7e6;
  border-color: #f7d58a;
}

.credit-badge--danger {
  color: #c2412d;
  background: #fff0ed;
  border-color: #f2b8ae;
}

.buy-btn {
  background: #dc2626 !important;
  border-color: #dc2626 !important;
}

.report-row {
  text-align: right;
}

.status-tip {
  color: #b45309;
  font-size: 13px;
  line-height: 1.7;
}

.comment-card {
  margin-top: 24px;
  padding: 24px;
}

.detail-error-card {
  margin-top: 0;
  text-align: center;
}

.comment-editor {
  display: grid;
  grid-template-columns: 1fr auto;
  gap: 12px;
  margin-bottom: 16px;
}

.comment-tip,
.empty-state {
  color: #64748b;
}

.comment-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.comment-item {
  display: flex;
  gap: 12px;
}

.comment-body {
  flex: 1;
}

.comment-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 6px;
}

.comment-name {
  font-weight: 600;
}

.comment-time {
  color: #94a3b8;
  font-size: 12px;
}

.comment-text {
  color: #475569;
  line-height: 1.7;
}

:deep(.trade-risk-dialog) .el-message-box {
  border-radius: 20px;
  padding: 8px 8px 4px;
}

:deep(.trade-risk-dialog) .el-message-box__title {
  font-size: 18px;
  font-weight: 700;
  color: #0f172a;
}

:deep(.trade-risk-dialog) .el-message-box__content {
  color: #475569;
  line-height: 1.8;
}

:deep(.trade-risk-dialog) .el-message-box__btns {
  padding-top: 8px;
}

@media (max-width: 768px) {
  .detail-card {
    grid-template-columns: 1fr;
  }

  .comment-editor {
    grid-template-columns: 1fr;
  }
}
</style>




