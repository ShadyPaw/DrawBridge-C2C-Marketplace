package com.cargoco.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class CreditScoreAiServiceV2Test {

    private static final float V2_AMOUNT_SCALER_MEAN = 226.6760755357186f;
    private static final float V2_AMOUNT_SCALER_SCALE = 269.87439335002f;

    @Test
    @DisplayName("transactionAmount always affects final risk in 5D compatibility mode")
    public void shouldKeepTransactionAmountEffectiveInFiveFeatureMode() {
        CreditScoreAiService service = new CreditScoreAiService();
        ReflectionTestUtils.setField(service, "inputFeatureCount", 5);

        CreditScoreAiService.RiskAssessment lowAmountAssessment = service.assessRisk(null, snapshot(120.0f, 95, 2.0f));
        CreditScoreAiService.RiskAssessment highAmountAssessment = service.assessRisk(null, snapshot(900.0f, 95, 2.0f));

        assertEquals(5, highAmountAssessment.getOnnxInputFeatureCount());
        assertTrue(highAmountAssessment.getCompensatedFeatures().contains("transactionAmount"));
        assertTrue(highAmountAssessment.getFinalComplianceScore() < lowAmountAssessment.getFinalComplianceScore());
    }

    @Test
    @DisplayName("4D compatibility mode documents reply and public credit compensation")
    public void shouldDocumentCompensationForFourFeatureMode() {
        CreditScoreAiService service = new CreditScoreAiService();
        ReflectionTestUtils.setField(service, "inputFeatureCount", 4);

        CreditScoreAiService.RiskAssessment assessment = service.assessRisk(null, snapshot(200.0f, 55, 24.0f));

        assertEquals(4, assessment.getOnnxInputFeatureCount());
        assertTrue(assessment.getCompensatedFeatures().contains("avgReplyHours"));
        assertTrue(assessment.getCompensatedFeatures().contains("publicCreditScore"));
    }

    @Test
    @DisplayName("4D model input uses the v2 amount scaler from training metadata")
    public void shouldAlignScaledAmountWithV2TrainingMeta() {
        CreditScoreAiService service = new CreditScoreAiService();
        ReflectionTestUtils.setField(service, "inputFeatureCount", 4);

        CreditScoreAiService.RiskAssessment amount120Assessment = service.assessRisk(null, snapshot(120.0f, 95, 2.0f));
        CreditScoreAiService.RiskAssessment amount900Assessment = service.assessRisk(null, snapshot(900.0f, 95, 2.0f));

        float scaled120 = extractScaledAmount(amount120Assessment.getModelInputTensor());
        float scaled900 = extractScaledAmount(amount900Assessment.getModelInputTensor());

        assertEquals((120.0f - V2_AMOUNT_SCALER_MEAN) / V2_AMOUNT_SCALER_SCALE, scaled120, 0.0001f);
        assertEquals((900.0f - V2_AMOUNT_SCALER_MEAN) / V2_AMOUNT_SCALER_SCALE, scaled900, 0.0001f);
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

        CreditScoreAiService fourFeatureService = new CreditScoreAiService();
        ReflectionTestUtils.setField(fourFeatureService, "inputFeatureCount", 4);
        CreditScoreAiService fiveFeatureService = new CreditScoreAiService();
        ReflectionTestUtils.setField(fiveFeatureService, "inputFeatureCount", 5);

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

    private float extractScaledAmount(String tensorSnapshot) {
        String normalized = tensorSnapshot.replace("[", "").replace("]", "");
        String[] parts = normalized.split(",");
        return Float.parseFloat(parts[parts.length - 1]);
    }
}
