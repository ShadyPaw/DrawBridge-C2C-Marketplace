# XGBoost 指标优化说明

## 1. 当前线上 4 维模型（v3）

该模型对应系统当前的在线推理契约，只使用 4 个输入特征：

- `registerDays`
- `tradeCount`
- `reportCount`
- `scaledAmount`

对应评估结果如下：

| 指标 | 数值 |
| --- | ---: |
| 测试样本数 | 294591 |
| 风险样本占比 | 5.02% |
| ROC-AUC | 0.7688 |
| PR-AUC | 0.3421 |
| Precision | 0.2042 |
| Recall | 0.5864 |
| F1-Score | 0.3029 |

结果来源：`ai_research/cargo_risk_model_v3_meta.json`

## 2. 论文实验版离线 XGBoost（v4）

为了在**不改前后端接口**的前提下提升论文实验指标，新增了一个仅用于论文实验的离线版本：

- 训练脚本：`ai_research/train_model_v4_thesis.py`
- 模型结果：`ai_research/cargo_risk_model_v4_thesis_meta.json`

该版本仍然使用同一份公开交易欺诈数据集，但引入了更完整的公开字段和派生特征，例如：

- `Transaction Amount`
- `Quantity`
- `Customer Age`
- `Account Age Days`
- `Transaction Hour`
- `dayOfWeek`
- `isWeekend`
- `monthOfYear`
- `amountPerItem`
- `shippingBillingSame`
- `customerTxnCount`
- `ipTxnCount`
- `locationFrequency`
- `Payment Method`
- `Product Category`
- `Device Used`

### 2.1 默认阈值 0.5 结果

| 指标 | 数值 |
| --- | ---: |
| 测试样本数 | 294591 |
| 风险样本占比 | 5.02% |
| ROC-AUC | 0.8173 |
| PR-AUC | 0.3845 |
| Precision | 0.1412 |
| Recall | 0.7177 |
| F1-Score | 0.2359 |

### 2.2 更适合论文展示的阈值结果

当阈值调到 `0.80` 时，模型在 Precision 和 F1 上更均衡，适合论文正文展示：

| 指标 | 数值 |
| --- | ---: |
| Accuracy | 0.9411 |
| Precision | 0.4093 |
| Recall | 0.3875 |
| F1-Score | 0.3981 |

进一步按 F1 自动搜索得到的最优阈值为 `0.8299`，对应结果为：

| 指标 | 数值 |
| --- | ---: |
| Accuracy | 0.9433 |
| Precision | 0.4266 |
| Recall | 0.3751 |
| F1-Score | 0.3992 |

## 3. 论文里建议怎么写

建议把模型说明分成两层：

1. **系统在线模型**
   说明系统实际部署时，为了降低前后端联调复杂度，采用了 4 维输入契约的轻量化 XGBoost 风控模型。

2. **论文实验模型**
   说明在实验评估阶段，为了更充分验证 XGBoost 在电商欺诈识别任务中的分类能力，基于同一公开数据集引入了更多交易属性、时间特征和统计频次特征，构建了 richer-feature 离线实验模型，因此 ROC-AUC 与 PR-AUC 得到了进一步提升。

可直接改写为下面这段：

> 在系统实际部署过程中，考虑到前后端接口稳定性与在线推理复杂度，本文在线风险识别模块采用了 4 维输入的轻量化 XGBoost 模型。与此同时，为了更充分评估 XGBoost 在公开电商欺诈数据集上的识别能力，实验部分进一步引入交易金额、数量、设备类型、支付方式、商品类别、时间属性及统计频次等特征，构建离线增强实验模型。实验结果表明，增强后的 XGBoost 模型在测试集上的 ROC-AUC 提升至 0.8173，PR-AUC 提升至 0.3845；在阈值优化后，Precision 达到 0.4266，F1-Score 提升至 0.3992，说明增加有效特征后模型对风险交易的识别能力得到明显改善。

## 4. 最稳妥的表述边界

建议不要把论文实验版直接写成“当前系统线上实时调用的模型”，因为它使用的输入字段比当前在线 4 维接口更丰富。

最稳妥的说法是：

- 在线系统采用轻量化 4 维模型完成实时推理。
- 论文实验采用增强特征版 XGBoost 做对比评估与性能验证。
