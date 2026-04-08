package com.cargoco.service;

import com.cargoco.entity.CreditTransactionRiskEvent;
import com.cargoco.mapper.CreditTransactionRiskEventMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditTransactionRiskEventServiceTest {

    @Mock
    private CreditTransactionRiskEventMapper creditTransactionRiskEventMapper;

    @InjectMocks
    private CreditTransactionRiskEventService creditTransactionRiskEventService;

    @Test
    @DisplayName("recordFinalEvent assembles and persists final transaction risk event")
    void shouldAssembleAndPersistFinalRiskEvent() {
        when(creditTransactionRiskEventMapper.insert(any(CreditTransactionRiskEvent.class))).thenReturn(1);

        TransactionVerificationService.VerificationResult verificationResult =
                new TransactionVerificationService.VerificationResult(
                        88,
                        87,
                        "LOW",
                        0.1200f,
                        0.8300f,
                        0.9000f,
                        0.4000f,
                        true,
                        "req-final-1",
                        200,
                        "PASS",
                        "璁㈠崟鍒涘缓鎴愬姛",
                        false,
                        20.0f,
                        4.0f,
                        1.0f,
                        3.0f,
                        2.0f,
                        90,
                        93,
                        "ModelBlend",
                        "TrustedHistory",
                        "[0.1,0.2,0.3,0.4]",
                        "PASS",
                        "PASS",
                        "璁㈠崟宸插垱寤猴紝璇峰強鏃跺畬鎴愭敮浠?"
                );
        verificationResult.setAiRawScore(84);
        verificationResult.setOnnxInputFeatureCount(4);
        verificationResult.setModelFeatures("registerDays,tradeCount,reportCount,avgReplyHours");
        verificationResult.setCompensatedFeatures("transactionAmount(amountPressureRule)");
        verificationResult.setRiskLevel("LOW");
        verificationResult.setRealNameVerified(true);

        creditTransactionRiskEventService.recordFinalEvent(
                1L,
                2L,
                900L,
                100L,
                "BUYER",
                "TRANSACTION_CREATE_ORDER_FINAL",
                120.0f,
                verificationResult
        );

        ArgumentCaptor<CreditTransactionRiskEvent> captor = ArgumentCaptor.forClass(CreditTransactionRiskEvent.class);
        verify(creditTransactionRiskEventMapper).insert(captor.capture());

        CreditTransactionRiskEvent event = captor.getValue();
        assertEquals(1L, event.getUserId());
        assertEquals(2L, event.getCounterpartyUserId());
        assertEquals(900L, event.getOrderId());
        assertEquals(100L, event.getProductId());
        assertEquals("BUYER", event.getUserRole());
        assertEquals("TRANSACTION_CREATE_ORDER_FINAL", event.getSceneCode());
        assertEquals(Integer.valueOf(87), event.getFinalComplianceScore());
        assertEquals("PASS", event.getRiskAction());
        assertEquals("PASS", event.getRiskReasonCode());
        assertEquals(Float.valueOf(0.1200f), event.getFraudProbability());
        assertEquals(Integer.valueOf(84), event.getAiRawScore());
        assertEquals(Float.valueOf(0.4000f), event.getAiWeight());
        assertEquals(Boolean.TRUE, event.getUsedModelInference());
        assertEquals("req-final-1", event.getRequestId());
        assertEquals("LOW", event.getRiskLevel());
        assertTrue(event.getFeatureSnapshotJson().contains("\"registerDays\":20.0"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"tradeCount\":4.0"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"transactionAmount\":120.0"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"publicCreditScore\":90"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"avgReplyHours\":3.0"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"completedTradeCount\":2.0"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"sellerCreditScore\":93"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"realNameVerified\":true"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"mainRiskFeature\":\"ModelBlend\""));
        assertTrue(event.getFeatureSnapshotJson().contains("\"subRiskFeature\":\"TrustedHistory\""));
        assertTrue(event.getFeatureSnapshotJson().contains("\"onnxInputFeatureCount\":4"));
        assertTrue(event.getFeatureSnapshotJson().contains("\"modelInputTensor\":\"[0.1,0.2,0.3,0.4]\""));
        assertTrue(event.getFeatureSnapshotJson().contains("\"modelFeatures\":\"registerDays,tradeCount,reportCount,avgReplyHours\""));
        assertTrue(event.getFeatureSnapshotJson().contains("\"compensatedFeatures\":\"transactionAmount(amountPressureRule)\""));
    }
}
