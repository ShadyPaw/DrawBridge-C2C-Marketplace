package com.cargoco.service;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.io.InputStream;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;

@Service
public class CreditScoreAiService {

    private static final double DEFAULT_AMOUNT_SCALER_MEAN = 226.6760755357186d;
    private static final double DEFAULT_AMOUNT_SCALER_SCALE = 269.87439335002d;
    private static final int DEFAULT_SCORE = 80;
    private static final float DEFAULT_REPLY_HOURS = 6.0f;
    private static final float BASE_AI_WEIGHT = 0.70f;
    private static final float MEDIUM_AMOUNT_THRESHOLD = 300.0f;
    private static final float HIGH_AMOUNT_THRESHOLD = 500.0f;
    private static final float VERY_HIGH_AMOUNT_THRESHOLD = 1000.0f;

    private OrtEnvironment env;
    private OrtSession session;
    private int inputFeatureCount = 4;
    private double amountScalerMean = DEFAULT_AMOUNT_SCALER_MEAN;
    private double amountScalerScale = DEFAULT_AMOUNT_SCALER_SCALE;

    @Value("${ai.risk.amount-scaler.mean:" + DEFAULT_AMOUNT_SCALER_MEAN + "}")
    public void setAmountScalerMean(double amountScalerMean) {
        this.amountScalerMean = amountScalerMean;
    }

    @Value("${ai.risk.amount-scaler.scale:" + DEFAULT_AMOUNT_SCALER_SCALE + "}")
    public void setAmountScalerScale(double amountScalerScale) {
        this.amountScalerScale = amountScalerScale;
    }

    /**
     * V2 分层语义：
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

    private static class ModelInputPlan {
        private final int onnxInputFeatureCount;
        private final float[][] inputTensor;
        private final String inputTensorSnapshot;
        private final String modelFeatures;
        private final String compensatedFeatures;
        private final boolean transactionAmountInModel;
        private final boolean publicCreditScoreInModel;
        private final boolean avgReplyHoursInModel;

        private ModelInputPlan(int onnxInputFeatureCount,
                               float[][] inputTensor,
                               String inputTensorSnapshot,
                               String modelFeatures,
                               String compensatedFeatures,
                               boolean transactionAmountInModel,
                               boolean publicCreditScoreInModel,
                               boolean avgReplyHoursInModel) {
            this.onnxInputFeatureCount = onnxInputFeatureCount;
            this.inputTensor = inputTensor;
            this.inputTensorSnapshot = inputTensorSnapshot;
            this.modelFeatures = modelFeatures;
            this.compensatedFeatures = compensatedFeatures;
            this.transactionAmountInModel = transactionAmountInModel;
            this.publicCreditScoreInModel = publicCreditScoreInModel;
            this.avgReplyHoursInModel = avgReplyHoursInModel;
        }
    }

    @PostConstruct
    public void init() {
        try {
            this.env = OrtEnvironment.getEnvironment();
            InputStream is = new ClassPathResource("ai/cargo_risk_model.onnx").getInputStream();
            byte[] modelBytes = StreamUtils.copyToByteArray(is);
            this.session = env.createSession(modelBytes);
            this.inputFeatureCount = resolveInputFeatureCount(this.session);
            System.out.println("[Credit AI] Model loaded successfully. amountScalerMean="
                    + String.format(Locale.US, "%.10f", amountScalerMean)
                    + ", amountScalerScale="
                    + String.format(Locale.US, "%.10f", amountScalerScale));
        } catch (Exception e) {
            System.err.println("[Credit AI] Initialization failed: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public RiskAssessment assessRisk(String requestId, RiskFeatureSnapshot snapshot) {
        ModelInputPlan plan = buildModelInputPlan(snapshot);

        if (session == null || env == null) {
            RiskAssessment assessment = buildRiskAssessment(
                    fallbackFraudProbability(snapshot),
                    snapshot,
                    false,
                    plan
            );
            logRiskInference(requestId, assessment);
            return assessment;
        }

        try {
            try (OnnxTensor tensor = OnnxTensor.createTensor(env, plan.inputTensor)) {
                try (OrtSession.Result result = session.run(Collections.singletonMap("float_input", tensor))) {
                    float[][] outputProbs = (float[][]) result.get(1).getValue();
                    RiskAssessment assessment = buildRiskAssessment(
                            sanitizeProbability(outputProbs[0][1]),
                            snapshot,
                            true,
                            plan
                    );
                    logRiskInference(requestId, assessment);
                    return assessment;
                }
            }
        } catch (Exception e) {
            System.err.println("[Credit AI] Calculation failed: " + e.getMessage());
            RiskAssessment assessment = buildRiskAssessment(
                    fallbackFraudProbability(snapshot),
                    snapshot,
                    false,
                    plan
            );
            logRiskInference(requestId, assessment);
            return assessment;
        }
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

    private ModelInputPlan buildModelInputPlan(RiskFeatureSnapshot snapshot) {
        float registerDays = snapshot.getRegisterDays();
        float tradeCount = snapshot.getTradeCount();
        float reportCount = snapshot.getReportCount();
        float avgReplyHours = sanitizeReplyHours(snapshot.getAvgReplyHours());
        float publicCreditScore = sanitizeCreditScore(snapshot.getPublicCreditScore());
        float scaledAmount = scaleTransactionAmount(snapshot.getTransactionAmount());

        /*
         * 保持当前 ONNX 文件兼容，不替换模型：
         * - 6 维及以上：registerDays, tradeCount, reportCount, avgReplyHours, publicCreditScore, transactionAmount
         * - 5 维：registerDays, tradeCount, reportCount, avgReplyHours, publicCreditScore
         *        transactionAmount 不进 ONNX，改由机制层 amountPressure 补偿
         * - 4 维：registerDays, tradeCount, reportCount, transactionAmount
         *        avgReplyHours 通过 replySignals 补偿，publicCreditScore 通过 staticConfidence 融合补偿
         */
        if (inputFeatureCount >= 6) {
            float[][] tensor = new float[][]{{ registerDays, tradeCount, reportCount, avgReplyHours, publicCreditScore, scaledAmount }};
            return new ModelInputPlan(
                    inputFeatureCount,
                    tensor,
                    toTensorSnapshot(tensor),
                    "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore,transactionAmount",
                    "none",
                    true,
                    true,
                    true
            );
        }
        if (inputFeatureCount >= 5) {
            float[][] tensor = new float[][]{{ registerDays, tradeCount, reportCount, avgReplyHours, publicCreditScore }};
            return new ModelInputPlan(
                    inputFeatureCount,
                    tensor,
                    toTensorSnapshot(tensor),
                    "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore",
                    "transactionAmount(amountPressureRule)",
                    false,
                    true,
                    true
            );
        }

        float[][] tensor = new float[][]{{ registerDays, tradeCount, reportCount, scaledAmount }};
        return new ModelInputPlan(
                inputFeatureCount,
                tensor,
                toTensorSnapshot(tensor),
                "registerDays,tradeCount,reportCount,transactionAmount",
                "avgReplyHours(replySignals),publicCreditScore(staticConfidenceBlend)",
                true,
                false,
                false
        );
    }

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

    private float sanitizeReplyHours(float avgReplyHours) {
        if (avgReplyHours <= 0) { return DEFAULT_REPLY_HOURS; }
        return Math.max(0.1f, Math.min(avgReplyHours, 72.0f));
    }

    private float sanitizeCreditScore(float creditScore) { return Math.max(0.0f, Math.min(creditScore, 120.0f)); }
    private float sanitizeProbability(float probability) { return Math.max(0.0f, Math.min(probability, 1.0f)); }
    private float clampConfidence(float confidence) { return Math.max(0.0f, Math.min(confidence, 1.0f)); }
    private float scaleTransactionAmount(float transactionAmount) {
        double scaler = amountScalerScale <= 0.0d ? DEFAULT_AMOUNT_SCALER_SCALE : amountScalerScale;
        return (float) ((transactionAmount - amountScalerMean) / scaler);
    }

    private String toTensorSnapshot(float[][] inputData) {
        if (inputData == null || inputData.length == 0 || inputData[0] == null) { return "[]"; }
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < inputData[0].length; i++) {
            if (i > 0) { builder.append(','); }
            builder.append(String.format(Locale.US, "%.4f", inputData[0][i]));
        }
        builder.append(']');
        return builder.toString();
    }

    private void logRiskInference(String requestId, RiskAssessment assessment) {
        String traceId = requestId == null ? "NO_REQUEST_ID" : requestId;
        System.out.println("[RiskInference][" + traceId + "] onnxInputFeatureCount=" + assessment.getOnnxInputFeatureCount()
                + ", tensor=" + assessment.getModelInputTensor()
                + ", modelFeatures=" + assessment.getModelFeatures()
                + ", compensatedFeatures=" + assessment.getCompensatedFeatures()
                + ", fraudProbability=" + String.format(Locale.US, "%.4f", assessment.getFraudProbability())
                + ", aiRawScore=" + assessment.getAiRawScore()
                + ", finalComplianceScore=" + assessment.getFinalComplianceScore()
                + ", mechanismCompensationDelta=" + String.format(Locale.US, "%.4f", assessment.getMechanismCompensationDelta())
                + ", aiWeight=" + String.format(Locale.US, "%.4f", assessment.getAiWeight())
                + ", usedModelInference=" + assessment.isUsedModelInference());
    }

    private int clampScore(int score) { return Math.max(0, Math.min(100, score)); }

    private int resolveInputFeatureCount(OrtSession session) {
        try {
            Map<String, ai.onnxruntime.NodeInfo> inputInfo = session.getInputInfo();
            if (inputInfo.isEmpty()) { return 4; }
            TensorInfo tensorInfo = (TensorInfo) inputInfo.values().iterator().next().getInfo();
            long[] shape = tensorInfo.getShape();
            if (shape.length >= 2 && shape[1] > 0) { return (int) shape[1]; }
        } catch (Exception e) {
            System.err.println("[Credit AI] Failed to resolve input feature count: " + e.getMessage());
        }
        return 4;
    }

    @PreDestroy
    public void cleanup() {
        try {
            if (session != null) { session.close(); }
            if (env != null) { env.close(); }
            System.out.println("[Credit AI] ONNX environment released.");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
