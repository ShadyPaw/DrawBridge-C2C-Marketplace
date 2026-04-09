import request from '../utils/request'

export const userApi = {
  login: (data) => request.post('/api/user/login', data),
  register: (data) => request.post('/api/user/register', data),
  getInfo: () => request.get('/api/user/info'),
  getDetail: (id) => request.get(`/api/user/detail/${id}`),
  update: (data) => request.put('/api/user/update', data),
  updatePassword: (data) => request.put('/api/user/password', data),
}

export const productApi = {
  list: (params) => request.get('/api/product/list', { params }),
  search: (params) => request.get('/api/product/search', { params }),
  detail: (id) => request.get(`/api/product/detail/${id}`),
  publish: (data) => request.post('/api/product/publish', data),
  update: (data) => request.put('/api/product/update', data),
  delete: (id) => request.delete(`/api/product/delete/${id}`),
  updateStatus: (id, status) => request.put(`/api/product/status/${id}`, null, { params: { status } }),
  myProducts: () => request.get('/api/product/my'),
}

export const categoryApi = {
  list: () => request.get('/api/category/list'),
  tree: () => request.get('/api/category/tree'),
}

export const orderApi = {
  create: (data) => request.post('/api/order/create', data),
  detail: (id) => request.get(`/api/order/detail/${id}`),
  pay: (id) => request.put(`/api/order/pay/${id}`),
  ship: (id) => request.put(`/api/order/ship/${id}`),
  receive: (id) => request.put(`/api/order/receive/${id}`),
  cancel: (id, reason) => request.put(`/api/order/cancel/${id}`, { reason }),
  applyRefund: (id, reason) => request.put(`/api/order/refund/apply/${id}`, { reason }),
  approveRefund: (id) => request.put(`/api/order/refund/approve/${id}`),
  rejectRefund: (id, reason) => request.put(`/api/order/refund/reject/${id}`, { reason }),
  buyerOrders: (params) => request.get('/api/order/buyer', { params }),
  sellerOrders: (params) => request.get('/api/order/seller', { params }),
}

export const messageApi = {
  send: (data) => request.post('/api/message/send', data),
  getByProduct: (productId) => request.get(`/api/message/product/${productId}`),
  delete: (id) => request.delete(`/api/message/delete/${id}`),
}

export const reviewApi = {
  add: (data) => request.post('/api/review/add', data),
  getByUser: (userId) => request.get(`/api/review/user/${userId}`),
  getByOrder: (orderId) => request.get(`/api/review/order/${orderId}`),
}

export const favoriteApi = {
  toggle: (productId) => request.post(`/api/favorite/toggle/${productId}`),
  list: () => request.get('/api/favorite/list'),
  check: (productId) => request.get(`/api/favorite/check/${productId}`),
}

export const reportApi = {
  submit: (data) => request.post('/api/report/submit', data),
}

export const feedbackApi = {
  create: (data) => request.post('/api/feedback/create', data),
}

export const aiCustomerServiceApi = {
  chat: (data) => request.post('/api/ai/customer-service/chat', data),
}

export const noticeApi = {
  list: () => request.get('/api/notice/list'),
  myNotices: () => request.get('/api/notice/my'),
  transactionList: () => request.get('/api/notice/transactions'),
  markRead: (id) => request.put(`/api/notice/read/${id}`),
  markAllRead: () => request.put('/api/notice/readAll'),
  markAllTransactionRead: () => request.put('/api/notice/transactions/readAll'),
  unreadCount: () => request.get('/api/notice/unreadCount'),
  transactionUnreadCount: () => request.get('/api/notice/transactions/unreadCount'),
}

export const bannerApi = {
  list: () => request.get('/api/banner/list'),
}

export const fileApi = {
  upload: (file) => {
    const formData = new FormData()
    formData.append('file', file)
    return request.post('/api/file/upload', formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  }
}

export const adminApi = {
  dashboard: () => request.get('/api/admin/dashboard'),
  userList: (params) => request.get('/api/admin/user/list', { params }),
  updateUserStatus: (id, status) => request.put(`/api/admin/user/status/${id}`, null, { params: { status } }),
  productList: (params) => request.get('/api/admin/product/list', { params }),
  auditProduct: (id, data) => request.put(`/api/admin/product/audit/${id}`, data),
  deleteProduct: (id) => request.delete(`/api/admin/product/delete/${id}`),
  orderList: (params) => request.get('/api/admin/order/list', { params }),
  orderDetail: (id) => request.get(`/api/admin/order/detail/${id}`),
  orderDelete: (id) => request.delete(`/api/admin/order/delete/${id}`),
  feedbackList: (params) => request.get('/api/admin/feedback/list', { params }),
  feedbackDetail: (id) => request.get(`/api/admin/feedback/${id}`),
  handleFeedback: (data) => request.post('/api/admin/feedback/handle', data),
  reportList: (params) => request.get('/api/admin/report/list', { params }),
  handleReport: (id, data) => request.put(`/api/admin/report/handle/${id}`, data),
  riskAuditList: (params) => request.get('/api/admin/risk-audit/list', { params }),
  noticeList: (params) => request.get('/api/admin/notice/list', { params }),
  addNotice: (data) => request.post('/api/admin/notice/add', data),
  updateNotice: (data) => request.put('/api/admin/notice/update', data),
  deleteNotice: (id) => request.delete(`/api/admin/notice/delete/${id}`),
  addCategory: (data) => request.post('/api/admin/category/add', data),
  updateCategory: (data) => request.put('/api/admin/category/update', data),
  deleteCategory: (id) => request.delete(`/api/admin/category/delete/${id}`),
  initData: () => request.post('/api/admin/init-data'),
}

export const transactionApi = {
  verify: (data) => request.post('/api/transaction/verify', data),
  createOrder: (data) => request.post('/api/transaction/create-order', data),
}

export const chatApi = {
  history: (params) => request.get('/api/chat/history', { params }),
  contacts: () => request.get('/api/chat/contacts'),
  unreadCount: () => request.get('/api/chat/unread'),
  markRead: (senderId) => request.put('/api/chat/read', null, { params: { senderId } }),
}

export const addressApi = {
  list: () => request.get('/api/address/list'),
  add: (data) => request.post('/api/address/add', data),
  update: (data) => request.put('/api/address/update', data),
  delete: (id) => request.delete(`/api/address/delete/${id}`),
}
