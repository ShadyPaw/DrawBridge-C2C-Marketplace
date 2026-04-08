# CargoCO GPT Handoff

更新时间：2026-04-06

## 1. 项目一句话

CargoCO 是一个前后端分离的 C2C 二手闲置交易平台，当前已经具备用户、商品、订单、聊天、评价、举报、后台管理等完整主流程，并在最近一轮开发中重点加入了 AI 风控、风险审计和公开信用分口径修正。

## 2. 这份文档的用途

这不是面对终端用户的 README，而是给后续 GPT/AI 协作者的项目交接说明。目标是让模型快速回答：

1. 这个项目现在做到哪一步了？
2. 最近在改什么？
3. 下一步最值得继续做什么？
4. 应该先看哪些文件？

## 3. 技术栈与运行环境

### 前端

- Vue 3
- Vue Router 4
- Pinia
- Element Plus
- Vite
- Axios

### 后端

- Spring Boot 2.7.18
- MyBatis + XML Mapper
- MySQL 8.0
- JWT 鉴权
- WebSocket 实时聊天
- ONNX Runtime Java 做风控推理

### 当前配置

- 后端端口：`8080`
- 数据库：`cargo_co`
- MySQL 连接：`localhost:3308`
- 上传目录：`E:/CargoCO/uploads/`
- ONNX 模型：`backend/src/main/resources/ai/cargo_risk_model.onnx`

关键配置文件：

- `backend/src/main/resources/application.yml`
- `frontend/src/utils/request.js`
- `frontend/src/router/index.js`

## 4. 仓库结构

```text
E:\CargoCO
├─ backend/         Spring Boot 后端
├─ frontend/        Vue 3 前端
├─ sql/             建表、补丁、演示数据、修复脚本
├─ docs/            README 之外的技术说明
├─ scripts/         演示数据与素材处理脚本
├─ uploads/         本地上传文件目录
├─ demo-assets/     演示素材
└─ ai_research/     风控模型相关研究/产物
```

## 5. 已实现的核心业务能力

### 用户侧

- 注册、登录、JWT 会话
- 个人资料维护
- 地址管理
- 用户主页
- 收藏、私信、通知

### 商品侧

- 商品发布、编辑、上下架、删除
- 商品列表、搜索、分类筛选
- 商品详情页
- 商品留言与回复

### 交易侧

- 下单、付款、发货、收货、取消
- 买家订单与卖家订单列表
- 交易评价

### 平台治理

- 举报提交
- 公告系统
- 商品审核
- 用户管理
- 分类管理
- 后台订单管理

### 风控与信用

- 公开信用分：`user.credit_score`
- 等级字段：`user.user_level`
- 交易前风控校验：`/api/transaction/verify`
- 风险审计后台页：`/admin/risk-audits`
- ONNX 风控模型推理
- 风险特征快照/审计相关服务已进入代码

## 6. 最近一轮开发的重点

最近改动的主题不是“补基本 CRUD”，而是“把公开信用体系和 AI 风控体系拆开，同时把风险审计做出来”。

### 已经明确的方向

1. 公开信用分和 AI 风险分不是同一回事。
2. 用户主页、商品详情页、个人中心应展示公开信用分，而不是临时风险分。
3. AI 风控分更适合用于交易拦截、后台审核、审计记录，不适合直接作为用户对外展示值。

### 已出现的新增/变更区域

- 后端：
  - `controller/AdminController.java`
  - `controller/ProductController.java`
  - `controller/TransactionController.java`
  - `service/CreditScoreAiService.java`
  - `service/TransactionVerificationService.java`
  - `service/CreditRiskAuditAsyncService.java`
  - `service/RiskFeatureSnapshotService.java`
  - `service/impl/DataInitServiceImpl.java`
- 前端：
  - `views/ProductDetail.vue`
  - `views/UserProfile.vue`
  - `views/my/MyCenter.vue`
  - `views/admin/RiskAudit.vue`
  - `utils/creditLevel.js`
- 数据与脚本：
  - `sql/alter_credit_record_add_risk_audit_fields.sql`
  - `sql/demo_seed_cn.sql`
  - `sql/demo_seed_cn_real_patch.sql`
  - `scripts/generate-demo-cn.ps1`

### 与近期改动强相关的现有文档

- `docs/project_full_spec.md`
- `docs/cargo_trade_technical_whitepaper.md`
- `docs/ai-credit-diagnosis.md`
- `docs/credit-display-and-test-users.md`

## 7. 当前重要业务规则

### 公开信用体系

- 使用数据库里的 `user.credit_score`
- 评价会驱动加减分
- 等级由信用分推导
- 前台用户可见信息应只依赖公开信用字段

### AI 风控体系

- 由 `TransactionVerificationService` 在交易前触发
- 调用 `CreditScoreAiService` 做风险推理
- 模型输入依赖用户行为特征和交易金额
- 风险结果更适合进入审计日志、风控页面、交易拦截链路

### 已确认的拦截逻辑

- 未实名用户不能发布商品
- 交易前存在风险校验
- 后台存在风险审计列表页

## 8. 关键入口文件

如果 GPT 要快速建立上下文，建议先读这些文件：

- `backend/src/main/resources/application.yml`
- `backend/src/main/java/com/cargoco/config/WebMvcConfig.java`
- `backend/src/main/java/com/cargoco/controller/AdminController.java`
- `backend/src/main/java/com/cargoco/controller/ProductController.java`
- `backend/src/main/java/com/cargoco/controller/TransactionController.java`
- `backend/src/main/java/com/cargoco/service/CreditScoreAiService.java`
- `backend/src/main/java/com/cargoco/service/TransactionVerificationService.java`
- `backend/src/main/java/com/cargoco/service/impl/UserServiceImpl.java`
- `backend/src/main/java/com/cargoco/service/impl/ProductServiceImpl.java`
- `backend/src/main/java/com/cargoco/service/impl/OrderServiceImpl.java`
- `frontend/src/router/index.js`
- `frontend/src/api/index.js`
- `frontend/src/utils/request.js`
- `frontend/src/views/ProductDetail.vue`
- `frontend/src/views/UserProfile.vue`
- `frontend/src/views/my/MyCenter.vue`
- `frontend/src/views/admin/RiskAudit.vue`

## 9. 接口面概览

### 公开接口

- `/api/user/*`
- `/api/product/*`
- `/api/category/*`
- `/api/order/*`
- `/api/message/*`
- `/api/review/*`
- `/api/favorite/*`
- `/api/report/*`
- `/api/notice/*`
- `/api/chat/*`
- `/api/address/*`
- `/api/transaction/*`

### 后台接口

- `/api/admin/dashboard`
- `/api/admin/user/list`
- `/api/admin/product/list`
- `/api/admin/order/list`
- `/api/admin/report/list`
- `/api/admin/risk-audit/list`
- `/api/admin/notice/*`
- `/api/admin/category/*`
- `/api/admin/init-data`

## 10. 本地启动方式

### 数据库

README 的默认方式是执行：

```bash
mysql -u root -p -P 3308 < sql/create_tables.sql
```

默认文档说明里提到初始管理员为：

- 用户名：`admin`
- 密码：`admin123`

### 后端

```bash
cd backend
mvn spring-boot:run
```

### 前端

```bash
cd frontend
npm install
npm run dev
```

## 11. 我已经帮你确认过的事实

截至 2026-04-06，本地基础构建是通的：

- 后端 `mvn -q -DskipTests compile` 成功
- 前端 `npm run build` 成功

前端构建有一个工程化提醒：

- 存在较大的 JS chunk，`frontend` 产物里主包约 `1.17 MB`，后续值得做 code splitting

## 12. 当前已知问题与技术债

### 高优先级

1. 公开信用分与 AI 风险分虽然方向上已经开始拆分，但数据库模型、VO、接口返回规范还没有完全收口。
2. 订单收货、商品状态变更等链路仍有事务一致性风险，尤其是“先查后改”的并发窗口。
3. `/api/admin/**` 在 `WebMvcConfig` 里主要是登录拦截，角色级鉴权仍不够硬。

### 中优先级

4. `frontend/src/utils/request.js` 仍在兼容 `200/0/20000` 多套成功码，说明后端返回体规范没有完全统一。
5. README、白皮书、诊断文档之间有重叠和轻微口径漂移，容易让新协作者误判“信用分”和“风险分”的职责边界。
6. 风控特征、审计记录、公开展示字段之间还需要更清晰的 DTO/VO 分层。

### 低优先级

7. 前端打包体积偏大，后续可做懒加载、拆包、公共依赖分离。
8. 仓库根目录有一些临时文件和 `.class` 文件，后续应清理并补 `.gitignore`。

## 13. 当前工作区状态

这个仓库不是干净工作区，已经存在较多未提交改动，主要集中在：

- 后端风控与交易相关服务
- 用户/商品/后台控制器
- 前端商品详情、用户主页、后台风险页
- SQL 修复脚本、演示数据、脚本工具

因此后续 GPT 如果要继续改代码，应该：

1. 先基于当前未提交状态理解上下文，不要假设仓库是干净主线。
2. 避免回滚与本次任务无关的本地改动。
3. 优先新增文档、VO、测试或小范围修复，再做大范围重构。

## 14. 最值得 GPT 先回答的问题

建议让 GPT 先做“分析 + 方案排序”，再决定是否直接改代码。

### 推荐优先级

1. 设计“公开信用分”和“AI 风险分”的最终数据边界。
2. 设计交易链路的事务一致性与并发安全方案。
3. 统一后端返回体与前端错误码处理。
4. 补强后台接口的角色鉴权。
5. 评估风险审计页和风险日志表是否还缺字段/缺查询维度。

## 15. 如果要让 GPT 直接接手，建议这样提问

可直接把下面这段发给 GPT：

```text
这是一个 Spring Boot + Vue 3 的二手交易平台 CargoCO。请先阅读 docs/GPT_HANDOFF.md，再结合 docs/ai-credit-diagnosis.md、docs/project_full_spec.md、backend/src/main/java/com/cargoco/service/TransactionVerificationService.java、backend/src/main/java/com/cargoco/service/CreditScoreAiService.java、frontend/src/views/admin/RiskAudit.vue，帮我判断下一步最值得做的 3 件事，并按“业务价值 / 风险 / 改动成本”排序。如果需要改代码，请先给一个不破坏现有脏工作区的最小实施方案。
```

## 16. 我对下一步的个人建议

如果只选一个方向先做，我建议优先完成：

### “信用体系与风险体系彻底分层”

理由：

- 这是当前文档和代码里最容易继续混淆的地方
- 它会直接影响前端展示、后台审计、数据库设计、接口契约
- 一旦边界明确，事务治理、风控日志、管理端展示都会更顺

一个比较稳的顺序是：

1. 明确字段和表设计
2. 收口后端 VO/DTO
3. 收口前端展示字段
4. 最后再补事务与并发治理

