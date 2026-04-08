# CargoTradeV1 系统架构与核心逻辑深度解剖白皮书

**编制日期**：2026-04-05
**版本**：v1.2 (代号: Deep Audit)
**目标读者**：AI 模型开发者 (Gemini)、后端架构师、产品经理

---

## 一、 系统全栈架构 (Full Stack Architecture)

CargoTradeV1 是一个基于信任机制的 C2C 闲置物品交易平台，其核心竞争力在于“AI 风险预估”与“信用等级拦截”的双重保障。

### 1. 技术栈物理分布
- **前端 (Vite + Vue3)**：
    - `src/api/index.js`：封装了所有 RESTful 接口，包含权限敏感的 `/api/admin/**` 路径。
    - `src/utils/request.js`：定义了全局 Axios 拦截器，通过白名单 `[200, 0, 20000]` 兼容不同控制器的业务成功码。
- **后端 (Spring Boot + Maven)**：
    - `com.cargoco.service`：业务逻辑核心，特别是风控逻辑。
    - `com.cargoco.websocket`：基于 JSR-356 的实时消息推送。
- **AI 推理 (ONNX Runtime)**：
    - 集成 `onnxruntime-java` 库，在 `CreditScoreAiService` 类中实现非阻塞的模型加载与张量计算。

---

## 二、 核心业务逻辑实现 (Detailed Logic Dissection)

### 1. AI 风险评估深度逻辑 (`CreditScoreAiService.java`)
本模块是系统最复杂的“软判决”中心。

- **初始化权重 (Static Calibration)**：
    - `MEAN_AMOUNT = 300.0f`：交易金额的统计平均值。
    - `STD_AMOUNT = 150.0f`：交易金额的标准差。
- **数据流 (Data Flow)**：
    1.  从 `TransactionVerificationService` 接收 5 维原始特征（注册时间、订单数、举报数、回复响应、基础分）。
    2.  进行 z-score 标准化：`(transactionAmount - 300) / 150`。
    3.  输入模型 `float_input` 节点，返回分类概率数组 `outputProbs`。
    4.  概率转化：`fraudProbability = outputProbs[0][1]`。
    5.  得分反馈：`rawScore = 100 - (fraudProbability * 100)`。
- **熔断机制**：`risk.model.suspend-threshold` (默认 0.85)。一旦 `fraudProbability > 0.85`，系统将触发自动化处罚逻辑。

### 2. 信用评分与“100 分上限”硬截断 (`ReviewServiceImpl.java`)
信用分不是无限增长的虚拟数值，而是具有严格上限的工业级指标。

- **评分公式**：
    - 好评 (Rating 3): `+5`
    - 差评 (Rating 1): `-10`
- **截断与原子一致性** (代码 62-65 行)：
    ```java
    int afterScore = Math.min(100, Math.max(0, beforeScore + changeValue));
    int actualChange = afterScore - beforeScore;
    ```
    *实现关键点*：为了防止流水记录 (`credit_record`) 出现无法解释的逻辑跃迁（如 99 分加 5 分变成 100 分，如果记录 +5 则数据不平），系统强制计算 `actualChange = 100 - 99 = 1`。

### 3. 三级拦截流水线 (`TransactionVerificationService.java`)
交易不仅仅是 `insert` 操作，而是一系列预验证：

- **Level 1: 物理状态校验**：商品状态是否为 1 (在售)，卖家是否为自己。
- **Level 2: AI 风险前置判定**：买家 `creditScore` < 60 时禁止下单；买家 `creditScore` < 80 且单笔金额 > 500 时拦截。
- **Level 3: 风险态势感知**：卖家 `creditScore` < 60，前端抛出 409 状态码，通过 `ElMessageBox.confirm` 强制用户点击确认以转移责任风险。

---

## 三、 数据库物理模型与 DDL 现状 (Physical Model)

### 1. 核心表结构解剖
- **`user`**：
    - `credit_score`：默认为 100，受 `ReviewService` 动态修正。
    - `status`：1 为正常，0 为封禁（受 AI 判定结果驱动）。
- **`order_info`**：
    - `order_status`：0:待付, 1:待发, 2:待收, 3:已完, 4:取消, 5:退款, 6:已退。
    - `deleted`：tinyint，用于逻辑删除，保护历史审计数据。
- **`product`**：
    - `audit_status`：0:待审, 1:通过, 2:拒绝。行政删除操作实为设置 `deleted = 1`。

---

## 四、 工业级缺陷分析 (Gaps & Weaknesses)

### 1. 事务不一致性风险 (Missing Atomic Chain)
- **分析方法**：查阅 `OrderServiceImpl.receive()`。
- **风险点**：更新订单为“已完成”与更新商品为“已售出”是两个数据库事务操作。在高并发或网络抖动下，可能出现“订单已打钱、商品还挂在首页”的异常场景。

### 2. 特征工程静态化 (Stagnant Features)
- **风险点**：特征权重全部在 `application.yml` 中静态配置或在代码中硬编码。缺乏自回归（SARIMA）或在线学习（Online Learning）能力。

### 3. 前端防御性渲染不足 (Incomplete Frontend Sanitization)
- **现状**：虽然我们在 `ProductDetail.vue` 加入了 `Math.min(100)`，但 `AppHeader` 上的通知数或用户头像侧的评分显示可能仍存在原始数据风险。

---

## 五、 给 Gemini 的深度分析指令 (Instructions for AI)

在辅助整理思路时，请重点考察：
1.  **分层拦截策略**：如何利用 `ExceptionInterceptor` 统一捕获 `VerificationResult` 中的业务异常并转化为标准 HTTP 状态码。
2.  **异步化解耦**：建议将 `ReportServiceImpl` 中的全域实时决策过程从主线程剥离，引入 `CompletableFuture` 或消息队列。
3.  **并发安全隔离**：如何利用 MySQL 的 `SELECT ... FOR UPDATE` 替代简单的 `findById` 后再 `update` 的“先查后写”潜在竞争风险。

---
**审计结论**：该工程逻辑紧密，特别是在信用分截断和风控拦截链的设计上体现了极高的工业完备性，现存问题主要集中在**极端并发场景下的数据一致性**与**跨服务调用的事务容错**上。
