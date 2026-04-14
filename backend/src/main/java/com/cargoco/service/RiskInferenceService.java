package com.cargoco.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 风险推理服务类 (V3 - Python 模型推理版)
 * <p>
 * 原版使用 ONNX Runtime 加载预训练的 XGBoost 模型进行实时交易风险评估。
 * V3 版本改为通过 {@link PythonRiskClient} 调用独立部署的 Python 推理服务。
 * <p>
 * 保留原有方法签名 {@link #predictRiskScore} 和 {@link #calculateUserRisk}，
 * 确保 {@link com.cargoco.service.impl.ReportServiceImpl} 和
 * {@link com.cargoco.controller.AdminController} 等调用方不需要修改。
 */
@Service
public class RiskInferenceService {

    private static final Logger log = LoggerFactory.getLogger(RiskInferenceService.class);

    private final PythonRiskClient pythonRiskClient;

    public RiskInferenceService(PythonRiskClient pythonRiskClient) {
        this.pythonRiskClient = pythonRiskClient;
    }

    /**
     * 预测交易风险评分 (违规概率)
     * 方法签名与原版一致，内部改为调用 Python 服务
     */
    public float predictRiskScore(float registerDays, float productCount, float reportCount, float transactionAmount) {
        try {
            String requestId = UUID.randomUUID().toString();
            RiskPredictRequest request = RiskPredictRequest.of(requestId, registerDays, productCount, reportCount, transactionAmount);
            RiskPredictResponse response = pythonRiskClient.predict(request);
            return response.getFraudProbability();
        } catch (Exception e) {
            log.error("[RiskInferenceService] Failed to predict risk score, returning 0.0: {}", e.getMessage());
            return 0.0f;
        }
    }

    /**
     * 辅助方法：为指定用户计算 AI 风险分
     * 方法签名与原版一致
     */
    public float calculateUserRisk(com.cargoco.entity.User user, float productCount, float reportCount) {
        if (user == null || user.getCreateTime() == null) return 0.0f;
        float registerDays = (float) ((System.currentTimeMillis() - user.getCreateTime().getTime()) / (1000 * 60 * 60 * 24));
        // 普适性风险评估，交易金额取历史均值 300.0f
        return predictRiskScore(registerDays, productCount, reportCount, 300.0f);
    }
}
