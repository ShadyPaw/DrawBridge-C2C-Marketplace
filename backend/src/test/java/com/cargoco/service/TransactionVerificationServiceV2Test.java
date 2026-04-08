package com.cargoco.service;

import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionVerificationServiceV2Test {

    @Mock
    private CreditScoreAiService creditScoreAiService;
    @Mock
    private RiskFeatureSnapshotService riskFeatureSnapshotService;
    @Mock
    private UserMapper userMapper;
    @Mock
    private ProductMapper productMapper;
    @Mock
    private CreditRiskAuditAsyncService creditRiskAuditAsyncService;
    @Mock
    private CreditTransactionRiskEventService creditTransactionRiskEventService;
    @Mock
    private OrderService orderService;

    @InjectMocks
    private TransactionVerificationService transactionVerificationService;

    @Test
    @DisplayName("V2: NEW_ACCOUNT 单独出现时不会 BLOCK")
    void shouldNotBlockWhenOnlyNewAccountSignalExists() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(2.0f, 2.0f, 0.0f, 2.0f, 88, 120.0f, true, 92, 2.0f),
                riskAssessment(82, 84)
        );

        assertEquals(200, result.getDecisionStatus());
        assertEquals("PASS", result.getRiskAction());
        assertEquals("PASS", result.getRiskReasonCode());
        assertFalse(result.isBlocked());
    }

    @Test
    @DisplayName("V2: LOW_HISTORY 单独出现时不会 BLOCK")
    void shouldNotBlockWhenOnlyLowHistorySignalExists() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(120.0f, 2.0f, 0.0f, 2.0f, 88, 120.0f, true, 92, 0.0f),
                riskAssessment(81, 83)
        );

        assertEquals(200, result.getDecisionStatus());
        assertEquals("PASS", result.getRiskAction());
        assertEquals("PASS", result.getRiskReasonCode());
        assertFalse(result.isBlocked());
    }

    @Test
    @DisplayName("V2: HIGH_AMOUNT 单独出现时不会 BLOCK")
    void shouldNotBlockWhenOnlyHighAmountSignalExists() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(120.0f, 4.0f, 0.0f, 2.0f, 92, 900.0f, true, 92, 2.0f),
                riskAssessment(84, 86)
        );

        assertEquals(200, result.getDecisionStatus());
        assertEquals("PASS", result.getRiskAction());
        assertEquals("PASS", result.getRiskReasonCode());
        assertFalse(result.isBlocked());
    }

    @Test
    @DisplayName("V2: LOW_HISTORY + HIGH_AMOUNT 升为 CONFIRM 而不是 BLOCK")
    void shouldConfirmWhenLowHistoryAndHighAmountAreCombined() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(120.0f, 2.0f, 0.0f, 2.0f, 88, 900.0f, true, 92, 0.0f),
                riskAssessment(78, 79)
        );

        assertEquals(409, result.getDecisionStatus());
        assertEquals("CONFIRM", result.getRiskAction());
        assertEquals("HIGH_AMOUNT", result.getRiskReasonCode());
        assertFalse(result.isBlocked());
    }

    @Test
    @DisplayName("V2: HIGH_RISK_SELLER 只触发 CONFIRM")
    void shouldConfirmWhenSellerIsHighRisk() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(120.0f, 4.0f, 0.0f, 2.0f, 92, 120.0f, true, 40, 3.0f),
                riskAssessment(86, 88)
        );

        assertEquals(409, result.getDecisionStatus());
        assertEquals("CONFIRM", result.getRiskAction());
        assertEquals("HIGH_RISK_SELLER", result.getRiskReasonCode());
        assertFalse(result.isBlocked());
    }

    @Test
    @DisplayName("V2: 模型低分且命中硬坏信号时才会 BLOCK HIGH_RISK_BUYER")
    void shouldBlockWhenModelIsLowAndHardBadSignalExists() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(3.0f, 16.0f, 3.0f, 18.0f, 55, 200.0f, true, 92, 5.0f),
                riskAssessment(32, 40)
        );

        assertEquals(403, result.getDecisionStatus());
        assertEquals("BLOCK", result.getRiskAction());
        assertEquals("HIGH_RISK_BUYER", result.getRiskReasonCode());
        assertTrue(result.isBlocked());
    }

    @Test
    @DisplayName("V2: 模型中等偏低但没有硬坏信号时进入 CONFIRM")
    void shouldConfirmWhenModelNeedsReviewWithoutHardBadSignals() {
        TransactionVerificationService.VerificationResult result = verifyWith(
                snapshot(120.0f, 4.0f, 0.0f, 2.0f, 85, 120.0f, true, 92, 2.0f),
                riskAssessment(48, 55)
        );

        assertEquals(409, result.getDecisionStatus());
        assertEquals("CONFIRM", result.getRiskAction());
        assertEquals("AI_REVIEW_REQUIRED", result.getRiskReasonCode());
        assertFalse(result.isBlocked());
    }

    @Test
    @DisplayName("V2: REAL_NAME_REQUIRED 仍然直接 BLOCK")
    void shouldStillBlockWhenRealNameIsMissing() {
        User buyer = buyer();
        Product product = product();
        RiskFeatureSnapshot snapshot = snapshot(0.0f, 0.0f, 0.0f, 6.0f, 88, 120.0f, false, 92, 0.0f);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 120.0f)).thenReturn(snapshot);

        TransactionVerificationService.VerificationResult result = transactionVerificationService.verify(1L, 100L, 120.0f);

        assertEquals(403, result.getDecisionStatus());
        assertEquals("BLOCK", result.getRiskAction());
        assertEquals("REAL_NAME_REQUIRED", result.getRiskReasonCode());
        verify(creditScoreAiService, never()).assessRisk(any(), any(RiskFeatureSnapshot.class));
        verify(creditRiskAuditAsyncService).recordRiskAudit(any(), any());
    }

    private TransactionVerificationService.VerificationResult verifyWith(RiskFeatureSnapshot snapshot,
                                                                        CreditScoreAiService.RiskAssessment assessment) {
        User buyer = buyer();
        Product product = product();

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, snapshot.getTransactionAmount())).thenReturn(snapshot);
        when(creditScoreAiService.assessRisk(any(), any(RiskFeatureSnapshot.class))).thenReturn(assessment);

        TransactionVerificationService.VerificationResult result =
                transactionVerificationService.verify(1L, 100L, snapshot.getTransactionAmount());

        verify(creditRiskAuditAsyncService).recordRiskAudit(any(), any());
        return result;
    }

    private CreditScoreAiService.RiskAssessment riskAssessment(int aiRawScore, int finalComplianceScore) {
        float fraudProbability = Math.max(0.0f, Math.min(1.0f, 1.0f - (aiRawScore / 100.0f)));
        return new CreditScoreAiService.RiskAssessment(
                aiRawScore,
                finalComplianceScore,
                fraudProbability,
                aiRawScore / 100.0f,
                0.88f,
                0.70f,
                0.0f,
                true,
                5,
                "[20,3,1,2.5,88]",
                "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore",
                "transactionAmount(amountPressureRule)"
        );
    }

    private RiskFeatureSnapshot snapshot(float registerDays,
                                         float tradeCount,
                                         float reportCount,
                                         float avgReplyHours,
                                         int publicCreditScore,
                                         float transactionAmount,
                                         boolean realNameVerified,
                                         int sellerCreditScore,
                                         float completedTradeCount) {
        return new RiskFeatureSnapshot(
                registerDays,
                tradeCount,
                reportCount,
                avgReplyHours,
                publicCreditScore,
                transactionAmount,
                realNameVerified,
                sellerCreditScore,
                completedTradeCount,
                false
        );
    }

    private User buyer() {
        User buyer = new User();
        buyer.setId(1L);
        buyer.setCreditScore(88);
        buyer.setCreateTime(new Date(System.currentTimeMillis() - 120L * 24 * 60 * 60 * 1000));
        return buyer;
    }

    private Product product() {
        Product product = new Product();
        product.setId(100L);
        product.setUserId(2L);
        product.setProductStatus(1);
        return product;
    }
}
