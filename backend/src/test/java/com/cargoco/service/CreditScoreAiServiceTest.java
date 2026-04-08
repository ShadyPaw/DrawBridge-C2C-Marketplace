package com.cargoco.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CreditScoreAiServiceTest {

    @Test
    @DisplayName("高静态分遇到高风险信号时，最终合规置信度应明显下调")
    public void shouldPreferAiRiskWhenConflictExists() {
        CreditScoreAiService service = new CreditScoreAiService();
        ReflectionTestUtils.setField(service, "inputFeatureCount", 5);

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
        assertEquals(0.65f, assessment.getFraudProbability(), 0.001f);
    }

    @Test
    @DisplayName("老用户且有成功订单时，AI 权重应下调到 0.4")
    public void shouldLowerAiWeightForTrustedUsers() {
        CreditScoreAiService service = new CreditScoreAiService();
        ReflectionTestUtils.setField(service, "inputFeatureCount", 5);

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
        assertTrue(assessment.getComplianceConfidence() >= 90, "可信老用户应保持高置信度");
    }
}