package com.cargoco.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CreditScoreAiService V2 兼容性测试 (V3 - Python 调用版)
 * 
 * 原版测试依赖 ONNX 本地推理和 inputFeatureCount 反射注入。
 * V3 改为通过 mock PythonRiskClient 返回指定 featureCount 来测试机制融合层行为。
 */
public class CreditScoreAiServiceV2Test {

    /**
     * 创建一个返回指定 featureCount 和 fraudProbability 的 mock client
     */
    private PythonRiskClient mockClient(int featureCount, float fraudProbability) {
        return new PythonRiskClient() {
            @Override
            public RiskPredictResponse predict(RiskPredictRequest request) {
                RiskPredictResponse response = new RiskPredictResponse();
                response.setRequestId(request.getRequestId() != null ? request.getRequestId() : "");
                response.setFraudProbability(fraudProbability);
                response.setModelVersion("test-mock");
                response.setFeatureCount(featureCount);
                response.setModelInputTensor("[0.0,0.0,0.0,0.0]");
                response.setUsedModelInference(true);
                response.setSuccess(true);
                return response;
            }
        };
    }

    @Test
    @DisplayName("transactionAmount always affects final risk in 5D compatibility mode")
    public void shouldKeepTransactionAmountEffectiveInFiveFeatureMode() {
        CreditScoreAiService service = new CreditScoreAiService(mockClient(5, 0.10f));

        CreditScoreAiService.RiskAssessment lowAmountAssessment = service.assessRisk(null, snapshot(120.0f, 95, 2.0f));
        CreditScoreAiService.RiskAssessment highAmountAssessment = service.assessRisk(null, snapshot(900.0f, 95, 2.0f));

        assertTrue(highAmountAssessment.getCompensatedFeatures().contains("transactionAmount"));
        assertTrue(highAmountAssessment.getFinalComplianceScore() < lowAmountAssessment.getFinalComplianceScore());
    }

    @Test
    @DisplayName("4D compatibility mode documents reply and public credit compensation")
    public void shouldDocumentCompensationForFourFeatureMode() {
        CreditScoreAiService service = new CreditScoreAiService(mockClient(4, 0.50f));

        CreditScoreAiService.RiskAssessment assessment = service.assessRisk(null, snapshot(200.0f, 55, 24.0f));

        assertTrue(assessment.getCompensatedFeatures().contains("avgReplyHours"));
        assertTrue(assessment.getCompensatedFeatures().contains("publicCreditScore"));
    }

    @Test
    @DisplayName("4D and 5D paths keep the same risk meaning for a risky large trade")
    public void shouldKeepConsistentRiskMeaningAcrossModelDimensions() {
        RiskFeatureSnapshot snapshot = new RiskFeatureSnapshot(
                45.0f,
                3.0f,
                2.0f,
                18.0f,
                72,
                900.0f,
                true,
                92,
                1.0f,
                false
        );

        CreditScoreAiService fourFeatureService = new CreditScoreAiService(mockClient(4, 0.40f));
        CreditScoreAiService fiveFeatureService = new CreditScoreAiService(mockClient(5, 0.40f));

        CreditScoreAiService.RiskAssessment fourFeatureAssessment = fourFeatureService.assessRisk(null, snapshot);
        CreditScoreAiService.RiskAssessment fiveFeatureAssessment = fiveFeatureService.assessRisk(null, snapshot);

        assertTrue(fourFeatureAssessment.getFinalComplianceScore() < 80);
        assertTrue(fiveFeatureAssessment.getFinalComplianceScore() < 80);
    }

    private RiskFeatureSnapshot snapshot(float transactionAmount, int publicCreditScore, float avgReplyHours) {
        return new RiskFeatureSnapshot(
                365.0f,
                3.0f,
                0.0f,
                avgReplyHours,
                publicCreditScore,
                transactionAmount,
                true,
                92,
                2.0f,
                false
        );
    }
}
