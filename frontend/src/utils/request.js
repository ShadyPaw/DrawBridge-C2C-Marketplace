import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const request = axios.create({
  baseURL: '',
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json'
  }
})

request.interceptors.request.use(
  config => {
    const token = localStorage.getItem('token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  error => Promise.reject(error)
)

request.interceptors.response.use(
  response => {
    const res = response.data
    const requestUrl = response.config?.url || ''
    if (res.code === 200 || res.code === 0 || res.code === 20000) {
      return res
    }

    if (!requestUrl.includes('/api/product/publish')) {
      ElMessage.error(res.message || '请求失败')
    }

    const businessError = new Error(res.message || '请求失败')
    businessError.response = {
      status: res.code || 500,
      data: res
    }
    return Promise.reject(businessError)
  },
  error => {
    if (error.response) {
      const status = error.response.status
      const requestUrl = error.config?.url || ''

      if (status === 401) {
        ElMessage.warning('登录已过期，请重新登录')
        localStorage.removeItem('token')
        localStorage.removeItem('user')
        router.push('/login')
      } else if (status === 403 || status === 409) {
        if (!requestUrl.includes('/api/transaction/verify') && !requestUrl.includes('/api/transaction/create-order')) {
          ElMessage.error(error.response.data?.message || '没有权限访问')
        }
      } else {
        ElMessage.error(error.response.data?.message || '网络错误')
      }
    } else {
      ElMessage.error('网络连接失败')
    }
    return Promise.reject(error)
  }
)

export default request
