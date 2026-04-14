package com.cargoco.service;

import com.cargoco.entity.CreditRecord;
import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TransactionVerificationServiceTest {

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
    @DisplayName("verify 成功放行时也会写入风控流水")
    public void shouldPersistRiskAuditRecordOnSafeVerify() {
        User buyer = new User();
        buyer.setId(1L);
        buyer.setCreditScore(88);
        buyer.setRealName("测试用户001");
        buyer.setIdCard("420101199001010001");
        buyer.setCreateTime(new Date(System.currentTimeMillis() - 20L * 24 * 60 * 60 * 1000));

        User seller = new User();
        seller.setId(2L);
        seller.setCreditScore(92);

        Product product = new Product();
        product.setId(100L);
        product.setUserId(2L);
        product.setProductStatus(1);

        RiskFeatureSnapshot snapshot = new RiskFeatureSnapshot(20.0f, 3.0f, 1.0f, 2.5f, 88, 120.0f, true, 92, 1.0f, false);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 120.0f)).thenReturn(snapshot);
        when(creditScoreAiService.assessRisk(any(), any(RiskFeatureSnapshot.class)))
                .thenReturn(new CreditScoreAiService.RiskAssessment(
                        85,
                        85,
                        0.15f,
                        0.85f,
                        0.88f,
                        0.40f,
                        0.0f,
                        true,
                        5,
                        "[20,3,1,2.5,88]",
                        "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore",
                        "transactionAmount(amountPressureRule)"
                ));

        TransactionVerificationService.VerificationResult result = transactionVerificationService.verify(1L, 100L, 120.0f);

        assertEquals(200, result.getDecisionStatus());
        assertEquals("LOW", result.getRiskLevel());
        assertNotNull(result.getRequestId());

        ArgumentCaptor<CreditRecord> recordCaptor = ArgumentCaptor.forClass(CreditRecord.class);
        ArgumentCaptor<String> requestIdCaptor = ArgumentCaptor.forClass(String.class);
        verify(creditRiskAuditAsyncService).recordRiskAudit(recordCaptor.capture(), requestIdCaptor.capture());

        CreditRecord record = recordCaptor.getValue();
        assertEquals(1L, record.getUserId());
        assertEquals(88, record.getBeforeScore());
        assertEquals(85, record.getAfterScore());
        assertEquals(1, record.getRecordType());
        assertEquals("LOW", record.getRiskLevel());
        assertEquals(result.getRequestId(), record.getRequestId());
        assertTrue(record.getRiskFeatures().contains("\"registerDays\""));
        assertTrue(record.getRiskFeatures().contains("\"tradeCount\":3.00"));
        assertTrue(record.getRiskFeatures().contains("\"publicCreditScore\":88"));
        assertTrue(record.getRiskFeatures().contains("\"sellerCreditScore\":92"));
        assertTrue(record.getRiskFeatures().contains("\"transactionAmount\":120.00"));
        assertTrue(record.getRiskFeatures().contains("\"productId\":100"));
        assertEquals(result.getRequestId(), requestIdCaptor.getValue());
    }

    @Test
    @DisplayName("未实名用户下单时直接拦截且不进入AI风控")
    public void shouldBlockVerifyWhenRealNameIsMissing() {
        User buyer = new User();
        buyer.setId(1L);
        buyer.setCreditScore(88);
        buyer.setRealName(null);
        buyer.setIdCard(null);

        User seller = new User();
        seller.setId(2L);
        seller.setCreditScore(92);

        Product product = new Product();
        product.setId(100L);
        product.setUserId(2L);
        product.setProductStatus(1);

        RiskFeatureSnapshot snapshot = new RiskFeatureSnapshot(0.0f, 0.0f, 0.0f, 6.0f, 88, 120.0f, false, 92, 0.0f, false);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 120.0f)).thenReturn(snapshot);

        TransactionVerificationService.VerificationResult result = transactionVerificationService.verify(1L, 100L, 120.0f);

        assertEquals(403, result.getDecisionStatus());
        assertEquals("REAL_NAME_REQUIRED", result.getRiskReasonCode());
        assertEquals("BLOCK", result.getRiskAction());
        verify(creditScoreAiService, never()).assessRisk(any(), any(RiskFeatureSnapshot.class));
        verify(creditRiskAuditAsyncService).recordRiskAudit(any(CreditRecord.class), any(String.class));
    }

    @Test
    @DisplayName("createOrderWithRisk success branch persists final transaction risk event")
    public void shouldPersistFinalRiskEventAfterOrderCreation() {
        User buyer = buyer();
        Product product = product(120.0f);
        RiskFeatureSnapshot snapshot = snapshot(20.0f, 3.0f, 1.0f, 2.5f, 88, 120.0f, true, 92, 1.0f);
        OrderInfo createdOrder = new OrderInfo();
        createdOrder.setId(900L);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 120.0f)).thenReturn(snapshot);
        when(creditScoreAiService.assessRisk(any(), any(RiskFeatureSnapshot.class))).thenReturn(riskAssessment(85, 85));
        when(orderService.createOrder(any(OrderInfo.class))).thenReturn(createdOrder);

        TransactionVerificationService.CreateOrderResult result =
                transactionVerificationService.createOrderWithRisk(1L, 100L, 200L, "safe", false);

        assertTrue(result.isCreated());
        assertFalse(result.isConfirmationRequired());
        assertEquals("PASS", result.getVerificationResult().getRiskAction());
        assertEquals(900L, result.getOrderInfo().getId());
        verify(creditTransactionRiskEventService).recordFinalEvent(
                eq(1L),
                eq(2L),
                eq(900L),
                eq(100L),
                eq("BUYER"),
                eq("TRANSACTION_CREATE_ORDER_FINAL"),
                eq(120.0f),
                argThat(v -> v != null
                        && "PASS".equals(v.getRiskAction())
                        && "PASS".equals(v.getRiskReasonCode())
                        && v.getDecisionStatus() == 200)
        );
    }

    @Test
    @DisplayName("createOrderWithRisk confirm branch persists final transaction risk event")
    public void shouldPersistFinalRiskEventWhenConfirmationIsRequired() {
        User buyer = buyer();
        Product product = product(900.0f);
        RiskFeatureSnapshot snapshot = snapshot(120.0f, 2.0f, 0.0f, 2.0f, 88, 900.0f, true, 92, 0.0f);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 900.0f)).thenReturn(snapshot);
        when(creditScoreAiService.assessRisk(any(), any(RiskFeatureSnapshot.class))).thenReturn(riskAssessment(78, 79));

        TransactionVerificationService.CreateOrderResult result =
                transactionVerificationService.createOrderWithRisk(1L, 100L, 200L, "need confirm", false);

        assertFalse(result.isCreated());
        assertTrue(result.isConfirmationRequired());
        assertEquals("CONFIRM", result.getVerificationResult().getRiskAction());
        verify(orderService, never()).createOrder(any(OrderInfo.class));
        verify(creditTransactionRiskEventService).recordFinalEvent(
                eq(1L),
                eq(2L),
                isNull(),
                eq(100L),
                eq("BUYER"),
                eq("TRANSACTION_CREATE_ORDER_FINAL"),
                eq(900.0f),
                argThat(v -> v != null
                        && "CONFIRM".equals(v.getRiskAction())
                        && v.getDecisionStatus() == 409)
        );
    }

    @Test
    @DisplayName("createOrderWithRisk defaults to CONFIRM when Python model inference is unavailable")
    public void shouldDefaultToConfirmWhenModelServiceIsDegraded() {
        User buyer = buyer();
        Product product = product(120.0f);
        RiskFeatureSnapshot snapshot = snapshot(20.0f, 3.0f, 0.0f, 2.0f, 88, 120.0f, true, 92, 1.0f);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 120.0f)).thenReturn(snapshot);
        when(creditScoreAiService.assessRisk(any(), any(RiskFeatureSnapshot.class)))
                .thenReturn(new CreditScoreAiService.RiskAssessment(
                        85,
                        85,
                        0.15f,
                        0.85f,
                        0.88f,
                        0.40f,
                        0.0f,
                        false,
                        0,
                        "[]",
                        "none(model-unavailable)",
                        "registerDays,tradeCount,reportCount(ruleFallback),avgReplyHours(replySignals),publicCreditScore(staticConfidenceBlend),transactionAmount(amountPressureRule)"
                ));

        TransactionVerificationService.CreateOrderResult result =
                transactionVerificationService.createOrderWithRisk(1L, 100L, 200L, "service degraded", false);

        assertFalse(result.isCreated());
        assertTrue(result.isConfirmationRequired());
        assertEquals("CONFIRM", result.getVerificationResult().getRiskAction());
        assertEquals("MODEL_SERVICE_DEGRADED", result.getVerificationResult().getRiskReasonCode());
        verify(orderService, never()).createOrder(any(OrderInfo.class));
    }

    @Test
    @DisplayName("final transaction risk event persistence failure does not break order flow")
    public void shouldNotBreakOrderFlowWhenFinalRiskEventPersistenceFails() {
        User buyer = buyer();
        Product product = product(120.0f);
        RiskFeatureSnapshot snapshot = snapshot(20.0f, 3.0f, 1.0f, 2.5f, 88, 120.0f, true, 92, 1.0f);
        OrderInfo createdOrder = new OrderInfo();
        createdOrder.setId(901L);

        when(userMapper.findById(1L)).thenReturn(buyer);
        when(productMapper.findById(100L)).thenReturn(product);
        when(riskFeatureSnapshotService.capture(buyer, product, 120.0f)).thenReturn(snapshot);
        when(creditScoreAiService.assessRisk(any(), any(RiskFeatureSnapshot.class))).thenReturn(riskAssessment(85, 85));
        when(orderService.createOrder(any(OrderInfo.class))).thenReturn(createdOrder);
        doThrow(new RuntimeException("boom"))
                .when(creditTransactionRiskEventService)
                .recordFinalEvent(any(), any(), any(), any(), any(), any(), any(), any());

        TransactionVerificationService.CreateOrderResult result =
                transactionVerificationService.createOrderWithRisk(1L, 100L, 200L, "safe", false);

        assertTrue(result.isCreated());
        assertFalse(result.isConfirmationRequired());
        assertEquals("PASS", result.getVerificationResult().getRiskAction());
        assertEquals(901L, result.getOrderInfo().getId());
        verify(orderService).createOrder(any(OrderInfo.class));
    }

    private User buyer() {
        User buyer = new User();
        buyer.setId(1L);
        buyer.setCreditScore(88);
        buyer.setRealName("娴嬭瘯鐢ㄦ埛001");
        buyer.setIdCard("420101199001010001");
        buyer.setCreateTime(new Date(System.currentTimeMillis() - 20L * 24 * 60 * 60 * 1000));
        return buyer;
    }

    private Product product(float price) {
        Product product = new Product();
        product.setId(100L);
        product.setUserId(2L);
        product.setProductStatus(1);
        product.setPrice(BigDecimal.valueOf(price));
        return product;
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

    private CreditScoreAiService.RiskAssessment riskAssessment(int aiRawScore, int finalComplianceScore) {
        return new CreditScoreAiService.RiskAssessment(
                aiRawScore,
                finalComplianceScore,
                0.15f,
                0.85f,
                0.88f,
                0.40f,
                0.0f,
                true,
                5,
                "[20,3,1,2.5,88]",
                "registerDays,tradeCount,reportCount,avgReplyHours,publicCreditScore",
                "transactionAmount(amountPressureRule)"
        );
    }
}
