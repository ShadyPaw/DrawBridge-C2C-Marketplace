<template>
  <div>
    <h2 class="page-title">账号设置</h2>
    <el-tabs>
      <el-tab-pane label="修改资料">
        <div class="verify-card">
          <div class="verify-row">
            <span class="verify-label">实名状态</span>
            <span :class="['verify-badge', verified ? 'verify-badge--ok' : 'verify-badge--pending']">
              {{ verified ? '已实名' : '未实名' }}
            </span>
          </div>
          <p class="verify-hint">未实名账号将无法发布商品或完成购买交易。</p>
        </div>

        <el-form :model="profileForm" label-width="88px" style="max-width: 520px; margin-top: 16px;">
          <el-form-item label="昵称"><el-input v-model="profileForm.nickname" /></el-form-item>
          <el-form-item label="手机号"><el-input v-model="profileForm.phone" /></el-form-item>
          <el-form-item label="邮箱"><el-input v-model="profileForm.email" /></el-form-item>
          <el-form-item label="性别">
            <el-radio-group v-model="profileForm.gender">
              <el-radio :value="1">男</el-radio>
              <el-radio :value="2">女</el-radio>
              <el-radio :value="0">保密</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="真实姓名">
            <el-input v-model="profileForm.realName" placeholder="请输入真实姓名" />
          </el-form-item>
          <el-form-item label="身份证号">
            <el-input v-model="profileForm.idCard" placeholder="请输入身份证号" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="saveProfile" :loading="saving">保存修改</el-button>
          </el-form-item>
        </el-form>
      </el-tab-pane>

      <el-tab-pane label="修改密码">
        <el-form ref="pwdRef" :model="pwdForm" :rules="pwdRules" label-width="100px" style="max-width: 500px; margin-top: 16px;">
          <el-form-item label="原密码" prop="oldPassword"><el-input v-model="pwdForm.oldPassword" type="password" show-password /></el-form-item>
          <el-form-item label="新密码" prop="newPassword"><el-input v-model="pwdForm.newPassword" type="password" show-password /></el-form-item>
          <el-form-item label="确认新密码" prop="confirmPassword"><el-input v-model="pwdForm.confirmPassword" type="password" show-password /></el-form-item>
          <el-form-item><el-button type="primary" @click="changePassword" :loading="changingPwd">修改密码</el-button></el-form-item>
        </el-form>
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { userApi } from '../../api'
import { useUserStore } from '../../stores/user'

const userStore = useUserStore()
const saving = ref(false)
const changingPwd = ref(false)
const pwdRef = ref()

const profileForm = reactive({
  nickname: '',
  phone: '',
  email: '',
  gender: 0,
  realName: '',
  idCard: ''
})

const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

const verified = computed(() => !!profileForm.realName && !!profileForm.idCard)

const validateConfirm = (r, v, cb) => {
  if (v !== pwdForm.newPassword) cb(new Error('两次密码输入不一致'))
  else cb()
}

const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码' }],
  newPassword: [{ required: true, message: '请输入新密码' }, { min: 6, message: '不少于6位' }],
  confirmPassword: [{ required: true, message: '请确认新密码' }, { validator: validateConfirm, trigger: 'blur' }]
}

onMounted(async () => {
  try {
    const r = await userApi.getInfo()
    Object.assign(profileForm, {
      nickname: r.data.nickname || '',
      phone: r.data.phone || '',
      email: r.data.email || '',
      gender: r.data.gender || 0,
      realName: r.data.realName || '',
      idCard: r.data.idCard || ''
    })
  } catch (e) {}
})

async function saveProfile() {
  saving.value = true
  try {
    const payload = {
      nickname: profileForm.nickname,
      phone: profileForm.phone,
      email: profileForm.email,
      gender: profileForm.gender,
      realName: profileForm.realName?.trim(),
      idCard: profileForm.idCard?.trim()
    }
    const r = await userApi.update(payload)
    userStore.updateUser(r.data)
    Object.assign(profileForm, {
      nickname: r.data.nickname || '',
      phone: r.data.phone || '',
      email: r.data.email || '',
      gender: r.data.gender || 0,
      realName: r.data.realName || '',
      idCard: r.data.idCard || ''
    })
    ElMessage.success(verified.value ? '资料已更新' : '资料已保存')
  } catch (e) {}
  finally {
    saving.value = false
  }
}

async function changePassword() {
  const valid = await pwdRef.value.validate().catch(() => false)
  if (!valid) return
  changingPwd.value = true
  try {
    await userApi.updatePassword(pwdForm)
    ElMessage.success('密码修改成功')
    Object.assign(pwdForm, { oldPassword: '', newPassword: '', confirmPassword: '' })
  } catch (e) {}
  finally {
    changingPwd.value = false
  }
}
</script>

<style scoped>
.page-title {
  font-size: 20px;
  font-weight: 600;
  margin-bottom: 16px;
}

.verify-card {
  max-width: 520px;
  padding: 16px 18px;
  border-radius: 12px;
  background: #fafafa;
  border: 1px solid #f0f0f0;
}

.verify-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.verify-label {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.verify-hint {
  margin: 10px 0 0;
  color: #64748b;
  font-size: 13px;
  line-height: 1.6;
}

.verify-badge {
  display: inline-flex;
  align-items: center;
  min-height: 28px;
  padding: 0 12px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 700;
}

.verify-badge--ok {
  color: #1f7a35;
  background: #edf9f0;
}

.verify-badge--pending {
  color: #9a6700;
  background: #fff7e6;
}
</style>
