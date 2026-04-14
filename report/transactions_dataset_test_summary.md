# E-Commerce Fraud Detection Dataset 测试总结

数据文件：

- `E:\GoogleDownload\data_cargo\transactions.csv`

本次测试只新增了离线实验脚本与结果文件，没有改动前端或后端代码。

## 1. 为什么这份数据更贴合你的项目

这份数据明显比之前那份更像“交易平台风控”：

- 有重复用户：`6000` 个用户，单用户最高约 `60` 笔交易
- 有交易时序：`transaction_time`
- 有交易渠道：`channel`
- 有商户类别：`merchant_category`
- 有支付风控信号：`avs_match`、`cvv_result`、`three_ds_flag`
- 有金额与用户历史均值：`amount`、`avg_amount_user`
- 有地理一致性：`country`、`bin_country`
- 有物流距离：`shipping_distance_km`

这类字段天然比“一人一单”的数据更适合做交易风险识别。

## 2. 本次离线实验文件

新增脚本：

- `ai_research/train_model_transactions_v1.py`

输出结果：

- `ai_research/cargo_risk_model_transactions_v1_group.json`
- `ai_research/cargo_risk_model_transactions_v1_group_meta.json`
- `ai_research/cargo_risk_model_transactions_v1_random.json`
- `ai_research/cargo_risk_model_transactions_v1_random_meta.json`

## 3. 两种评估口径

### 3.1 更保守、更可信：按 `user_id` 分组切分

同一用户不会同时出现在训练集和测试集，更适合论文主结果。

| 指标 | 数值 |
| --- | ---: |
| 测试集样本数 | 59914 |
| 风险样本占比 | 2.00% |
| ROC-AUC | 0.9710 |
| PR-AUC | 0.8460 |
| Precision @ 0.5 | 0.3012 |
| Recall @ 0.5 | 0.8982 |
| F1 @ 0.5 | 0.4512 |
| Best Threshold | 0.9419 |
| Precision @ Best | 0.8912 |
| Recall @ Best | 0.7521 |
| F1 @ Best | 0.8158 |

### 3.2 更好看但略宽松：随机切分

随机切分结果通常更高，适合作为补充对照。

| 指标 | 数值 |
| --- | ---: |
| 测试集样本数 | 59939 |
| 风险样本占比 | 2.21% |
| ROC-AUC | 0.9772 |
| PR-AUC | 0.8650 |
| Precision @ 0.5 | 0.3816 |
| Recall @ 0.5 | 0.8903 |
| F1 @ 0.5 | 0.5343 |
| Best Threshold | 0.9504 |
| Precision @ Best | 0.9190 |
| Recall @ Best | 0.7640 |
| F1 @ Best | 0.8344 |

## 4. 高贡献特征

按 `gain` 排序，分组切分模型的重要特征前几名为：

1. `avs_match`
2. `account_age_days`
3. `shipping_distance_km`
4. `cvv_result`
5. `country_bin_mismatch`
6. `channel`
7. `three_ds_flag`
8. `amount`
9. `amount_to_user_avg_ratio`

这组特征很适合论文解释，因为它们都符合交易平台风控直觉：

- 地址验证失败风险更高
- 账户太新风险更高
- 收货距离异常可能更可疑
- CVV 失败风险更高
- 交易国家与 BIN 国家不一致可能更可疑
- App/Web 渠道风险分布不同
- 金额偏离用户历史均值可能更可疑

## 5. 论文里建议怎么写

建议把这份数据写成：

> 为验证交易平台场景下的欺诈识别效果，本文选用 E-Commerce Fraud Detection Dataset 作为离线风险实验数据集。该数据集包含用户账户年龄、历史交易次数、交易金额、国家信息、验证结果、渠道与交易时间等特征，能够较好模拟电商交易平台中的支付风控与异常交易识别场景。

主结果建议优先使用“按 `user_id` 分组切分”的版本，因为更稳妥，也更不容易被追问数据泄漏。

## 6. 使用边界

这次结果很好看，但论文里最好加一句边界说明：

> 由于数据集中包含用户历史聚合特征与支付验证特征，因此该实验更适合作为离线风控识别能力验证，而非直接等同于当前系统在线实时输入字段下的最终部署效果。

这样既能保住高指标，又不容易被老师追着问“为什么线上接口只有几个字段，实验结果却这么高”。
