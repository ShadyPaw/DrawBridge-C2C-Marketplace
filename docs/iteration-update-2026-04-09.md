# 2026-04-09 迭代更新

## 本轮主题

本轮迭代主要围绕三块能力展开：

- 接入 AI 在线客服能力，补齐面向用户侧的智能问答入口
- 新增用户反馈提交通道和后台反馈处理能力
- 收紧后台公告管理边界，避免交易通知混入普通公告编辑流

## 已完成改动

### 1. AI 客服能力接入

- 后端新增 AI 客服配置类与服务实现：
  - `AiCustomerServiceProperties`
  - `BailianCompatibleChatClient`
  - `AiCustomerServiceService`
  - `AiCustomerServiceServiceImpl`
- 新增接口：
  - `POST /api/ai/customer-service/chat`
- 在 `application.yml` 中加入 `ai.customer-service` 配置：
  - `provider`
  - `base-url`
  - `model`
  - `temperature`
  - `connect-timeout-ms`
  - `read-timeout-ms`
- 前端新增 AI 客服相关组件入口：
  - `AiCustomerServiceDialog.vue`
  - `CustomerServiceDrawer.vue`
  - `CustomerSupportDrawer.vue`
  - `OnlineCustomerServiceDrawer.vue`
- 前端 `api/index.js` 新增 `aiCustomerServiceApi.chat`
- 浮动操作面板已接入客服相关入口，用户侧可以直接发起 AI 咨询

### 2. 用户反馈闭环

- 后端新增反馈实体、Mapper、Service、Controller：
  - `UserFeedback`
  - `UserFeedbackMapper`
  - `UserFeedbackService`
  - `UserFeedbackServiceImpl`
  - `FeedbackController`
- 新增数据库脚本：
  - `sql/add_user_feedback_table.sql`
- 前端新增反馈提交组件：
  - `FeedbackDialog.vue`
- 前端新增接口：
  - `feedbackApi.create`
- 后台新增反馈管理页面：
  - `frontend/src/views/admin/FeedbackManage.vue`
- 管理端新增接口：
  - `GET /api/admin/feedback/list`
  - `GET /api/admin/feedback/{id}`
  - `POST /api/admin/feedback/handle`
- 路由已挂载到后台管理端：
  - `/admin/feedback`

### 3. 后台治理与公告边界收口

- `AdminController` 新增反馈列表、反馈详情、反馈处理接口
- 公告管理接口收口为只处理 `type = 1` 的系统公告
- 编辑和删除公告前增加存在性校验与类型校验
- 交易通知被显式禁止在公告管理界面中编辑或删除
- `NoticeService` / `NoticeServiceImpl` 新增 `getById`
- `NoticeManage.vue` 去掉公告类型切换，固定按系统公告维护

### 4. 参数校验与异常处理补强

- `GlobalExceptionHandler` 新增 `MethodArgumentNotValidException` 处理
- 当请求参数校验失败时，后端会优先返回首个字段错误信息
- 这能减少前端拿到泛化异常提示的问题，方便反馈表单和客服接口做更清晰的提示

### 5. 测试补充

- 新增或更新以下测试：
  - `AdminControllerTest`
  - `AiCustomerServiceControllerTest`
  - `FeedbackControllerTest`
  - `AiCustomerServiceServiceImplTest`
  - `UserFeedbackServiceImplTest`

## 本轮影响面

### 用户侧

- 用户可以通过浮动入口发起 AI 客服咨询
- 用户可以提交反馈，形成问题上报入口

### 管理端

- 管理员可以集中查看用户反馈、查看详情并处理反馈
- 公告管理和交易通知边界更清晰，误操作风险下降

### 配置与部署

- 新环境需要补充 AI 客服配置项
- 数据库需要执行 `sql/add_user_feedback_table.sql`

## 验证建议

- 后端编译：`mvn -q -DskipTests compile`
- 前端构建：`npm run build`
- 联调重点：
  - AI 客服入口是否能正常打开并返回回答
  - 用户反馈是否能成功提交
  - 后台反馈列表、详情、处理流是否可用
  - 公告管理是否只展示系统公告

## 后续建议

- 给 AI 客服增加限流、降级和调用日志，避免外部模型故障直接影响主流程
- 为反馈处理增加状态流转枚举和操作审计字段
- 把客服会话与用户反馈做关联，形成“咨询 -> 反馈 -> 后台处理”的完整链路
