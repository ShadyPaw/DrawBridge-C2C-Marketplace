# CargoTradeV1 全量技术规格与逻辑解剖说明书

**审计时间**：2026-04-05
**文档性质**：现有代码逻辑 1:1 解剖（非设计文档，而是对现有源码的真实记录）

---

## 一、 系统架构与技术栈 (Technical Stack)

- **前端 (Frontend)**：
    - 框架：Vue 3.x (Composition API)
    - 路由：Vue Router 4.x
    - 状态：Pinia
    - 组件库：Element Plus
    - 网络：Axios (封装于 `src/utils/request.js`)
- **后端 (Backend)**：
    - 框架：Spring Boot 2.7.18
    - ORM：MyBatis (XML 映射模式)
    - 数据库：MySQL 8.0 (运行于 3308 端口)
    - 通讯：WebSocket (JSR-356 标准实现)
    - 安全：JSON Web Token (JWT)

---

## 二、 核心 AI 风控模块实现 (`CreditScoreAiService.java`)

本模块是系统的“大脑”，负责对交易风险进行实时评估。

### 1. 模型加载与初始化
- **物理路径**：`src/main/resources/ai/cargo_risk_model.onnx`
- **运行环境**：ONNX Runtime (Java SDK)
- **输入层**：固定权重 `float_input`，根据模型版本支持 4 维或 5 维向量。

### 2. 特征工程逻辑 (Feature Engineering)
系统提取以下 5 个维度的特征：
1.  **registerDays**：用户注册天数（`System.currentTimeMillis() - createTime`）。
2.  **productCount**：用户历史发布的商品订单关联总数（通过 `orderInfoMapper.countByUserId` 获取）。
3.  **reportCount**：全域举报数（包含商品、用户、聊天的聚合统计）。
4.  **avgReplyTime**：平均回复时长（取自 `chat_message` 表的回复时间差，默认值为 6 小时）。
5.  **publicCreditScore**：用户当前的静态信用分（数据库 `credit_score` 字段）。

### 3. 数据归一化 (Normalization)
- **金额变换**：代码中定义了 `MEAN_AMOUNT = 300.0f` 和 `STD_AMOUNT = 150.0f`。
- **Scaling 逻辑**：`scaledAmount = (transactionAmount - 300) / 150`。这确保了在输入模型前，交易金额被标准化。

### 4. 判定与逻辑回退
- **欺诈概率输出**：模型输出 `fraudProbability`（0.0 到 1.0）。
- **得分转化**：`rawScore = 100 - (fraudProbability * 100)`。
- **规则兜底 (Fallback)**：若模型执行异常，进入 `buildRuleBasedScore`：
    - 如果信用分 < 60，锁定为 25 分。
    - 如果举报 > 3 次且回复慢 > 12 小时，锁定为 40 分。

---

## 三、 信用体系与 100 分上限逻辑

### 1. 业务分值规则 (`ReviewServiceImpl.java`)
- **加分项**：好评 (`rating=3`) -> `+5` 分。
- **扣分项**：差评 (`rating=1`) -> `-10` 分。
- **中评**：分值无变动。

### 2. 100 分强力截断实现
- **存储逻辑**：`afterScore = Math.min(100, Math.max(0, beforeScore + changeValue))`。
- **审计一致性**：计算 `actualChange = afterScore - beforeScore`。
    - *示例*：当前 98 分，得好评 (+5)，截断后为 100 分。流水记录中的 `changeValue` 记录为 `+2`，而非逻辑值的 `+5`。

### 3. 等级阈值定义
- **等级 3 (优)**：分值 >= 91。
- **等级 2 (中)**：分值 [60, 90]。
- **等级 1 (低)**：分值 < 60。

---

## 四、 交易拦截流水线 (`TransactionVerificationService.java`)

系统在 `ProductDetail.vue` 的 `confirmBuy` 阶段触发拦截校验：

1.  **买家黑名单拦截**：买家信用分 < 60 直接报 `403`。
2.  **金额风险拦截**：买家分 < 80 且交易金额 > 500 元，触发 AI 预警。
3.  **卖家风险预警**：卖家分 < 60，前端抛出 `409 Conflict`，要求用户点击“确定”二次确认后方可下单。

---

## 五、 实时通讯与消息推送 (`ChatWebSocketServer.java`)

### 1. 会话管理
- **容器**：使用 `ConcurrentHashMap<Long, Session> onlineSessions`。
- **端点**：`/ws/chat/{userId}`。

### 2. 消息流转
- **落库**：消息在推送前先通过 `chatMessageMapper` 写入数据库，设置 `is_read = 0`。
- **双向推送**：同时向接收方和发送方回推消息，回推内容包含服务端生成的 `createTime` 和 `id`，用于前端 UI 更新。

---

## 六、 数据库 DDL 核心约束现状

- **user 表**：存储 `credit_score` (int) 和 `user_level` (int)。
- **order_info 表**：包含 `deleted` 字段 (tinyint)，用于逻辑删除。
- **product 表**：包含 `product_status` (1:在售, 2:下架, 3:已售) 和 `audit_status` (0:待审, 1:通过, 2:拒绝)。

---

## 七、 现存缺陷与待优化点 (The Cold Truth)

1.  **原子性缺失**：在 `receive` 确认收货方法中，修改订单状态和修改商品状态是分步进行的，缺乏全局事务的物理强保障。
2.  **前端硬编码白名单**：`request.js` 中的 `res.code === 200 || res.code === 0` 是为了适配不同 Controller 层不统一的返回规范，反映了后端返回体 DTO 尚未完全标准化。
3.  **性能风险**：`findDetailById` 在 SQL 中使用了子查询来获取封面图，在列表查询场景下会产生 `N+1` 查询问题。
4.  **安全盲点**：管理后台接口 (`/api/admin/**`) 虽然有 JWT 校验，但在拦截器层面未对 `role` 进行严格的分级鉴权。

---
**文档说明完毕**：该文档完全基于对 `e:/CargoCO` 目录下 40 余个核心源码文件的逆向分析得出。
