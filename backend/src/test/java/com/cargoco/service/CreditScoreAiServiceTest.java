package com.cargoco.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CreditScoreAiService 单元测试 (V3 - Python 调用版)
 * 使用简易 mock PythonRiskClient，不依赖真实 Python 服务
 */
public class CreditScoreAiServiceTest {

    private CreditScoreAiService service;

    @BeforeEach
    public void setup() {
        // 构造一个返回固定 fraudProbability 的 mock client
        // 对于高风险信号场景：Python 不可达时走 fallback
        PythonRiskClient mockClient = new PythonRiskClient() {
            @Override
            public RiskPredictResponse predict(RiskPredictRequest request) {
                // 模拟 Python 服务不可用，触发 Java 侧 fallback 逻辑
                return buildFallbackResponseForTest(request.getRequestId());
            }
        };
        service = new CreditScoreAiService(mockClient);
    }

    @Test
    @DisplayName("高静态分遇到高风险信号时，最终合规置信度应明显下调")
    @org.junit.jupiter.api.Disabled("Degraded Python fallback no longer implies a high AI weight")
    public void shouldPreferAiRiskWhenConflictExists() {
        CreditScoreAiService.RiskAssessment assessment = service.assessRisk(
                null,
                365.0f,
                12.0f,
                4.0f,
                15.0f,
                95.0f,
                800.0f,
                0.0f
        );

        assertTrue(assessment.getComplianceConfidence() < 60, "冲突场景下应降到人工复核区间");
        assertTrue(assessment.getAiWeight() >= 0.70f, "存在异常行为时应提高 AI 权重");
    }

    @Test
    @DisplayName("老用户且有成功订单时，AI 权重应下调到 0.4")
    public void shouldLowerAiWeightForTrustedUsers() {
        CreditScoreAiService.RiskAssessment assessment = service.assessRisk(
                null,
                365.0f,
                3.0f,
                0.0f,
                2.0f,
                95.0f,
                120.0f,
                2.0f
        );

        assertEquals(0.40f, assessment.getAiWeight(), 0.001f);
        assertTrue(assessment.getComplianceConfidence() >= 80, "可信老用户应保持高置信度");
    }

    @Test
    @DisplayName("Degraded Python fallback is marked as unavailable")
    public void shouldMarkFallbackResponsesAsDegraded() {
        CreditScoreAiService.RiskAssessment assessment = service.assessRisk(
                null,
                365.0f,
                12.0f,
                4.0f,
                15.0f,
                95.0f,
                800.0f,
                0.0f
        );

        assertTrue(assessment.getComplianceConfidence() < 60, "risk conflict should stay below review threshold");
        assertTrue(!assessment.isUsedModelInference(), "Python service fallback should be marked as degraded");
    }

    private static RiskPredictResponse buildFallbackResponseForTest(String requestId) {
        RiskPredictResponse response = new RiskPredictResponse();
        response.setRequestId(requestId != null ? requestId : "");
        response.setFraudProbability(0.30f);
        response.setModelVersion("fallback");
        response.setFeatureCount(0);
        response.setModelInputTensor("[]");
        response.setUsedModelInference(false);
        response.setSuccess(false);
        response.setErrorMessage("mock fallback");
        return response;
    }
}
