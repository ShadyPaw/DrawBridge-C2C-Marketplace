# 数据集优化结论

## 1. 当前公开电商欺诈数据集为什么不适合你的 4 维风控模型

当前数据集：`Fraudulent_E-Commerce_Transaction_Data.csv`

体检结论：

- 总样本数：`1,472,952`
- 正样本占比：`5.01%`
- `Customer ID` 唯一值数：`1,472,952`
- `Customer ID` 最高出现次数：`1`
- `IP Address` 唯一值数：`1,472,651`
- `IP Address` 最高出现次数：`2`

这意味着：

1. `tradeCount = groupby(Customer ID).count()` 恒等于 `1`
2. `reportCount = groupby(IP Address).count()` 几乎总是 `1`

也就是说，你当前在线 4 维模型里的两个关键代理特征几乎没有信息量。

进一步统计：

- `tradeCount` 只有 `1` 个唯一值
- `reportCount` 只有 `2` 个唯一值
- `reportCount <= 1` 的占比约为 `99.96%`

因此，这份公开数据集与当前系统的“注册天数 / 交易次数 / 举报次数 / 风险金额”语义并不匹配，模型上限天然受限。

## 2. 为什么调参提升有限

当前公开数据集本身能提供的有效信号主要集中在少数连续变量上：

- `Account Age Days` 单变量 AUC 约 `0.6827`
- `Transaction Hour` 单变量 AUC 约 `0.6504`
- `Transaction Amount` 单变量 AUC 约 `0.6456`

而类别字段几乎没有区分度：

- `Payment Method` 各类别欺诈率几乎一致
- `Product Category` 各类别欺诈率几乎一致
- `Device Used` 各类别欺诈率几乎一致
- `Shipping Address == Billing Address` 也几乎没有明显区分能力

所以，这类数据集就算做 richer-feature 实验，当前我跑出来的离线增强版也只提升到：

- ROC-AUC：`0.8173`
- PR-AUC：`0.3845`

这已经说明问题主要在数据，而不只是模型。

## 3. 两条更现实的数据方案

### 方案 A：继续使用公开数据集，但把它改成“离线增强实验数据”

适用场景：

- 你想保留公开数据来源
- 想让论文更真实、风险更低

优点：

- 公开来源，最好解释
- 不容易被质疑“自造结果”

缺点：

- 指标上限有限
- 很难讲成特别强的风控能力

当前全量实验结果：

- 训练脚本：`ai_research/train_model_v4_thesis.py`
- 结果文件：`ai_research/cargo_risk_model_v4_thesis_meta.json`
- ROC-AUC：`0.8173`
- PR-AUC：`0.3845`
- 最优 F1 阈值下 Precision：`0.4266`
- 最优 F1 阈值下 Recall：`0.3751`
- 最优 F1 阈值下 F1：`0.3992`

### 方案 B：换成“系统语义对齐的仿真数据集”

适用场景：

- 你更在意论文叙述闭环
- 你想让数据字段和系统接口真正对齐
- 允许明确写成“仿真实验数据集”

当前已生成的版本：

- 数据生成脚本：`ai_research/generate_mock_data_v2.py`
- 数据文件：`ai_research/train_data_v2.csv`
- 训练脚本：`ai_research/train_model_v5_simulated.py`
- 结果文件：`ai_research/cargo_risk_model_v5_simulated_meta.json`

该版本使用的字段与系统请求语义对齐：

- `register_days`
- `trade_count`
- `report_count`
- `avg_reply_hours`
- `public_credit_score`
- `transaction_amount`

全量实验结果：

- ROC-AUC：`0.9150`
- PR-AUC：`0.6638`
- 默认阈值下 Precision：`0.3512`
- 默认阈值下 Recall：`0.8368`
- 默认阈值下 F1：`0.4947`
- 最优 F1 阈值下 Precision：`0.6029`
- 最优 F1 阈值下 Recall：`0.6264`
- 最优 F1 阈值下 F1：`0.6144`

注意：

- 这个方案必须在论文里明确写成“仿真实验数据集”或“系统场景模拟数据集”
- 不能冒充真实公开交易数据

## 4. 如果你决定直接换公开数据集，优先考虑这几类

更合适的公开数据方向：

1. 具有重复用户 / 重复终端 / 时序交易结构的数据集
2. 能支持账户级或设备级统计特征的数据集
3. 最好带有欺诈场景和时间演化特征

可优先考虑：

1. [IEEE-CIS Fraud Detection](https://www.kaggle.com/competitions/ieee-fraud-detection)
   交易与身份字段更丰富，更适合做高维欺诈识别实验。
2. [PaySim](https://www.kaggle.com/datasets/ealaxi/paysim1)
   金融交易仿真数据，适合做时序与交易行为风险建模。
3. [Credit Card Fraud Detection (ULB)](https://www.kaggle.com/datasets/mlg-ulb/creditcardfraud)
   经典真实刷卡欺诈数据，但业务语义字段较弱，更偏通用分类实验。
4. [Fraud Detection Handbook Simulator](https://fraud-detection-handbook.github.io/fraud-detection-handbook/Chapter_3_GettingStarted/SimulatedDataset.html)
   强调可复现实验和交易时序结构，比你当前这份公开电商数据更适合讲“欺诈检测方法”。

## 5. 最稳妥的建议

如果你想要“论文稳、老师不容易追着问”：

- 正文主结果优先用 **方案 B：系统语义对齐的仿真数据集**
- 同时保留 **方案 A：公开数据集增强实验** 作为补充对照

这样讲法最顺：

1. 在线系统采用轻量化风险推理接口。
2. 公开电商数据用于补充验证通用欺诈识别能力。
3. 系统语义对齐的仿真数据用于验证本系统业务规则下的风险识别效果。

这比强行把当前这份公开数据讲成“非常适合你的系统”要稳得多。
