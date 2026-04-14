package com.cargoco.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * 信用风控 AI 服务 (V3 - Python 模型推理版)
 * <p>
 * 改造说明：
 *   原版 V2 在本类中直接使用 ONNX Runtime 执行本地推理。
 *   V3 改为通过 {@link PythonRiskClient} 调用独立部署的 Python 推理服务。
 *   其余"机制融合层"逻辑（aiWeight / mechanismCompensation / staticConfidence）保持不变。
 * <p>
 * 降级策略：
 *   Python 服务不可用或超时时，PythonRiskClient 已返回降级 fraudProbability (0.30)。
 *   本类将降级结果标记为 usedModelInference=false，触发完整的规则补偿分支。
 */
@Service
public class CreditScoreAiService {

    private static final Logger log = LoggerFactory.getLogger(CreditScoreAiService.class);

    private static final double DEFAULT_AMOUNT_SCALER_MEAN = 226.6760755357186d;
    private static final double DEFAULT_AMOUNT_SCALER_SCALE = 269.87439335002d;
    private static final int DEFAULT_SCORE = 80;
    private static final float DEFAULT_REPLY_HOURS = 6.0f;
    private static final float BASE_AI_WEIGHT = 0.70f;
    private static final float MEDIUM_AMOUNT_THRESHOLD = 300.0f;
    private static final float HIGH_AMOUNT_THRESHOLD = 500.0f;
    private static final float VERY_HIGH_AMOUNT_THRESHOLD = 1000.0f;

    private final PythonRiskClient pythonRiskClient;

    @Value("${ai.risk.amount-scaler.mean:" + DEFAULT_AMOUNT_SCALER_MEAN + "}")
    private double amountScalerMean;

    @Value("${ai.risk.amount-scaler.scale:" + DEFAULT_AMOUNT_SCALER_SCALE + "}")
    private double amountScalerScale;

    public CreditScoreAiService(PythonRiskClient pythonRiskClient) {
        this.pythonRiskClient = pythonRiskClient;
    }

    /**
     * V2 分层语义（不变）：
     * 1. aiRawScore / fraudProbability：模型层
     * 2. finalComplianceScore：机制融合层
     * 3. riskAction / riskReasonCode / riskReasonText：业务决策层（由 TransactionVerificationService 输出）
     */
    public static class RiskAssessment {
        private final int aiRawScore;
        private final int finalComplianceScore;
        private final float fraudProbability;
        private final float aiConfidence;
        private final float staticConfidence;
        private final float aiWeight;
        private final float mechanismCompensationDelta;
        private final boolean usedModelInference;
        private final int onnxInputFeatureCount;
        private final String modelInputTensor;
        private final String modelFeatures;
        private final String compensatedFeatures;

        public RiskAssessment(int aiRawScore,
                              int finalComplianceScore,
                              float fraudProbability,
                              float aiConfidence,
                              float staticConfidence,
                              float aiWeight,
                              float mechanismCompensationDelta,
                              boolean usedModelInference,
                              int onnxInputFeatureCount,
                              String modelInputTensor,
                              String modelFeatures,
                              String compensatedFeatures) {
            this.aiRawScore = aiRawScore;
            this.finalComplianceScore = finalComplianceScore;
            this.fraudProbability = fraudProbability;
            this.aiConfidence = aiConfidence;
            this.staticConfidence = staticConfidence;
            this.aiWeight = aiWeight;
            this.mechanismCompensationDelta = mechanismCompensationDelta;
            this.usedModelInference = usedModelInference;
            this.onnxInputFeatureCount = onnxInputFeatureCount;
            this.modelInputTensor = modelInputTensor;
            this.modelFeatures = modelFeatures;
            this.compensatedFeatures = compensatedFeatures;
        }

        public int getAiRawScore() { return aiRawScore; }
        public int getFinalComplianceScore() { return finalComplianceScore; }
        public int getComplianceConfidence() { return finalComplianceScore; }
        public float getFraudProbability() { return fraudProbability; }
        public float getAiConfidence() { return aiConfidence; }
        public float getStaticConfidence() { return staticConfidence; }
        public float getAiWeight() { return aiWeight; }
        public float getMechanismCompensationDelta() { return mechanismCompensationDelta; }
        public boolean isUsedModelInference() { return usedModelInference; }
        public int getOnnxInputFeatureCount() { return onnxInputFeatureCount; }
        public String getModelInputTensor() { return modelInputTensor; }
        public String getModelFeatures() { return modelFeatures; }
        public String getCompensatedFeatures() { return compensatedFeatures; }
    }

    /**
     * 内部 —— 跟踪某次推理的模型输入参数，用于后续机制补偿判断
     */
    private static class ModelInputPlan {
        private final int onnxInputFeatureCount;
        private final String inputTensorSnapshot;
        private final String modelFeatures;
        private final String compensatedFeatures;
        private final boolean transactionAmountInModel;
        private final boolean publicCreditScoreInModel;
        private final boolean avgReplyHoursInModel;

        private ModelInputPlan(int onnxInputFeatureCount,
                               String inputTensorSnapshot,
                               String modelFeatures,
                               String compensatedFeatures,
                               boolean transactionAmountInModel,
                               boolean publicCreditScoreInModel,
                               boolean avgReplyHoursInModel) {
            this.onnxInputFeatureCount = onnxInputFeatureCount;
            this.inputTensorSnapshot = inputTensorSnapshot;
            this.modelFeatures = modelFeatures;
            this.compensatedFeatures = compensatedFeatures;
            this.transactionAmountInModel = transactionAmountInModel;
            this.publicCreditScoreInModel = publicCreditScoreInModel;
            this.avgReplyHoursInModel = avgReplyHoursInModel;
        }
    }

    // =========================================================================
    //  核心入口：assessRisk
    // =========================================================================

    public RiskAssessment assessRisk(String requestId, RiskFeatureSnapshot snapshot) {
        // 1. 构建请求 DTO 并调用 Python 服务
        RiskPredictRequest predictRequest = RiskPredictRequest.fromSnapshot(requestId, snapshot);
        RiskPredictResponse predictResponse = pythonRiskClient.predict(predictRequest);

        // 2. 根据 Python 返回的 featureCount 构造 plan
        boolean usedModel = predictResponse.isSuccess() && predictResponse.isUsedModelInference();
        int featureCount = predictResponse.getFeatureCount() > 0 ? predictResponse.getFeatureCount() : 4;
        String tensorStr = predictResponse.getModelInputTensor() != null ? predictResponse.getModelInputTensor() : "[]";

        ModelInputPlan plan = buildModelInputPlanFromResponse(featureCount, tensorStr);

        // 3. 使用 Python 返回的 fraudProbability 走机制融合层（保持与原版完全一致）
        float fraudProbability = usedModel
                ? sanitizeProbability(predictResponse.getFraudProbability())
                : fallbackFraudProbability(snapshot);

        RiskAssessment assessment = buildRiskAssessment(fraudProbability, snapshot, usedModel, plan);
        logRiskInference(requestId, assessment);
        return assessment;
    }

    public RiskAssessment assessRisk(String requestId,
                                     float registerDays,
                                     float tradeCount,
                                     float reportCount,
                                     float avgReplyHours,
                                     float publicCreditScore,
                                     float transactionAmount,
                                     float completedTradeCount) {
        return assessRisk(
                requestId,
                new RiskFeatureSnapshot(
                        registerDays,
                        tradeCount,
                        reportCount,
                        avgReplyHours,
                        Math.round(publicCreditScore),
                        transactionAmount,
                        true,
                        100,
                        completedTradeCount,
                        false
                )
        );
    }

    // =========================================================================
    //  ModelInputPlan 构造（基于 Python 返回的 featureCount）
    // =========================================================================

    private ModelInputPlan buildModelInputPlanFromResponse(int featureCount, String tensorSnapshot) {
        if (featureCount >= 6) {
            return new ModelInputPlan(
                    featureCount,
                    tensorSnapshot,
                    "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore,transactionAmount",
                    "none",
                    true,
                    true,
                    true
            );
        }
        if (featureCount >= 5) {
            return new ModelInputPlan(
                    featureCount,
                    tensorSnapshot,
                    "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore",
                    "transactionAmount(amountPressureRule)",
                    false,
                    true,
                    true
            );
        }
        // 4 维
        return new ModelInputPlan(
                featureCount,
                tensorSnapshot,
                "registerDays,tradeCount,reportCount,transactionAmount",
                "avgReplyHours(replySignals),publicCreditScore(staticConfidenceBlend)",
                true,
                false,
                false
        );
    }

    // =========================================================================
    //  机制融合层（与原版 V2 完全一致，未做任何改动）
    // =========================================================================

    private RiskAssessment buildRiskAssessment(float fraudProbability,
                                               RiskFeatureSnapshot snapshot,
                                               boolean usedModelInference,
                                               ModelInputPlan plan) {
        float normalizedFraudProbability = sanitizeProbability(fraudProbability);
        float aiConfidence = 1.0f - normalizedFraudProbability;
        int aiRawScore = clampScore(Math.round(aiConfidence * 100.0f));
        float staticConfidence = sanitizeCreditScore(snapshot.getPublicCreditScore()) / 100.0f;
        float aiWeight = calculateAiWeight(snapshot, plan);
        float blendedConfidence = (aiConfidence * aiWeight) + (staticConfidence * (1.0f - aiWeight));
        float mechanismCompensationDelta = calculateMechanismCompensation(snapshot, plan, usedModelInference);
        float finalConfidence = clampConfidence(blendedConfidence + mechanismCompensationDelta);

        if (!hasHardRiskSignal(snapshot)
                && snapshot.getPublicCreditScore() >= 100
                && !hasMaterialAmountPressure(snapshot)
                && !hasSlowReplyPressure(snapshot)) {
            finalConfidence = Math.max(finalConfidence, DEFAULT_SCORE / 100.0f);
        }

        int finalComplianceScore = clampScore(Math.round(finalConfidence * 100.0f));
        return new RiskAssessment(
                aiRawScore,
                finalComplianceScore,
                normalizedFraudProbability,
                aiConfidence,
                staticConfidence,
                aiWeight,
                mechanismCompensationDelta,
                usedModelInference,
                plan.onnxInputFeatureCount,
                plan.inputTensorSnapshot,
                resolveModelFeatures(plan, usedModelInference),
                resolveCompensatedFeatures(plan, usedModelInference)
        );
    }

    private float calculateAiWeight(RiskFeatureSnapshot snapshot, ModelInputPlan plan) {
        if (snapshot.getRegisterDays() < 7.0f) {
            return 0.80f;
        }
        if (snapshot.getRegisterDays() > 30.0f && snapshot.getCompletedTradeCount() > 0.0f) {
            return 0.40f;
        }

        float weight = BASE_AI_WEIGHT;
        if (plan.onnxInputFeatureCount < 6) {
            weight -= 0.05f;
        }
        if (!plan.avgReplyHoursInModel) {
            weight -= 0.05f;
        }
        if (!plan.publicCreditScoreInModel) {
            weight -= 0.05f;
        }
        if (snapshot.getReportCount() > 0.0f) {
            weight += Math.min(0.10f, snapshot.getReportCount() * 0.02f);
        }
        if (sanitizeReplyHours(snapshot.getAvgReplyHours()) > 12.0f) {
            weight += 0.05f;
        }
        if (snapshot.getTradeCount() > 20.0f) {
            weight += 0.03f;
        }
        if (snapshot.getPublicCreditScore() >= 90.0f && !hasHardRiskSignal(snapshot)) {
            weight -= 0.08f;
        }
        return Math.max(0.30f, Math.min(weight, 0.90f));
    }

    private float calculateMechanismCompensation(RiskFeatureSnapshot snapshot,
                                                 ModelInputPlan plan,
                                                 boolean usedModelInference) {
        float compensation = 0.0f;

        if (!usedModelInference || !plan.transactionAmountInModel) {
            compensation += calculateTransactionAmountCompensation(snapshot);
        }
        if (!usedModelInference || !plan.avgReplyHoursInModel) {
            compensation += calculateReplyHoursCompensation(snapshot);
        }

        return compensation;
    }

    private float calculateTransactionAmountCompensation(RiskFeatureSnapshot snapshot) {
        float amount = snapshot.getTransactionAmount();
        if (amount >= VERY_HIGH_AMOUNT_THRESHOLD) {
            return -0.12f;
        }
        if (amount > HIGH_AMOUNT_THRESHOLD) {
            return -0.08f;
        }
        if (amount >= MEDIUM_AMOUNT_THRESHOLD) {
            return -0.03f;
        }
        if (snapshot.getCompletedTradeCount() > 0.0f && amount < 150.0f) {
            return 0.02f;
        }
        return 0.0f;
    }

    private float calculateReplyHoursCompensation(RiskFeatureSnapshot snapshot) {
        float safeReplyHours = sanitizeReplyHours(snapshot.getAvgReplyHours());
        if (safeReplyHours > 24.0f) {
            return -0.06f;
        }
        if (safeReplyHours > 12.0f) {
            return -0.04f;
        }
        if (safeReplyHours <= 2.0f) {
            return 0.02f;
        }
        return 0.0f;
    }

    private float fallbackFraudProbability(RiskFeatureSnapshot snapshot) {
        if (hasHardRiskSignal(snapshot)) {
            if (snapshot.getPublicCreditScore() < 60.0f) {
                return 0.85f;
            }
            if (snapshot.getReportCount() > 3.0f && sanitizeReplyHours(snapshot.getAvgReplyHours()) > 12.0f) {
                return 0.65f;
            }
            return 0.45f;
        }
        if (snapshot.getPublicCreditScore() > 90.0f) {
            return 0.08f;
        }
        if (snapshot.getPublicCreditScore() >= 60.0f) {
            return 0.25f;
        }
        return 0.50f;
    }

    private boolean hasHardRiskSignal(RiskFeatureSnapshot snapshot) {
        float safeReplyHours = sanitizeReplyHours(snapshot.getAvgReplyHours());
        return snapshot.getPublicCreditScore() < 60.0f
                || (snapshot.getReportCount() > 3.0f && safeReplyHours > 12.0f)
                || (snapshot.getRegisterDays() < 7.0f && snapshot.getTradeCount() > 15.0f);
    }

    private boolean hasMaterialAmountPressure(RiskFeatureSnapshot snapshot) {
        return snapshot.getTransactionAmount() > HIGH_AMOUNT_THRESHOLD;
    }

    private boolean hasSlowReplyPressure(RiskFeatureSnapshot snapshot) {
        return sanitizeReplyHours(snapshot.getAvgReplyHours()) > 12.0f;
    }

    private String resolveModelFeatures(ModelInputPlan plan, boolean usedModelInference) {
        if (!usedModelInference) {
            return "none(model-unavailable)";
        }
        return plan.modelFeatures;
    }

    private String resolveCompensatedFeatures(ModelInputPlan plan, boolean usedModelInference) {
        if (!usedModelInference) {
            return "registerDays,tradeCount,reportCount(ruleFallback),avgReplyHours(replySignals),publicCreditScore(staticConfidenceBlend),transactionAmount(amountPressureRule)";
        }
        return plan.compensatedFeatures;
    }

    // =========================================================================
    //  工具方法（与原版一致）
    // =========================================================================

    private float sanitizeReplyHours(float avgReplyHours) {
        if (avgReplyHours <= 0) { return DEFAULT_REPLY_HOURS; }
        return Math.max(0.1f, Math.min(avgReplyHours, 72.0f));
    }

    private float sanitizeCreditScore(float creditScore) { return Math.max(0.0f, Math.min(creditScore, 120.0f)); }
    private float sanitizeProbability(float probability) { return Math.max(0.0f, Math.min(probability, 1.0f)); }
    private float clampConfidence(float confidence) { return Math.max(0.0f, Math.min(confidence, 1.0f)); }
    private int clampScore(int score) { return Math.max(0, Math.min(100, score)); }

    private void logRiskInference(String requestId, RiskAssessment assessment) {
        String traceId = requestId == null ? "NO_REQUEST_ID" : requestId;
        log.info("[RiskInference][{}] featureCount={}, tensor={}, modelFeatures={}, compensatedFeatures={}, "
                        + "fraudProbability={}, aiRawScore={}, finalComplianceScore={}, "
                        + "mechanismCompensationDelta={}, aiWeight={}, usedModelInference={}",
                traceId,
                assessment.getOnnxInputFeatureCount(),
                assessment.getModelInputTensor(),
                assessment.getModelFeatures(),
                assessment.getCompensatedFeatures(),
                String.format(Locale.US, "%.4f", assessment.getFraudProbability()),
                assessment.getAiRawScore(),
                assessment.getFinalComplianceScore(),
                String.format(Locale.US, "%.4f", assessment.getMechanismCompensationDelta()),
                String.format(Locale.US, "%.4f", assessment.getAiWeight()),
                assessment.isUsedModelInference());
    }
}
