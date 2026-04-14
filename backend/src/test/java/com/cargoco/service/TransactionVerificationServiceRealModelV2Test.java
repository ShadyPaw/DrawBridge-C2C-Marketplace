package com.cargoco.service;

import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.Mockito.when;

/**
 * TransactionVerificationService V2 集成测试 (V3 - Python 调用版)
 *
 * 原版使用真实 ONNX 模型文件。V3 改为 mock PythonRiskClient，
 * 以不同 fraudProbability 模拟模型返回，验证决策链路仍然正确。
 */
@ExtendWith(MockitoExtension.class)
class TransactionVerificationServiceRealModelV2Test {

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

    private CreditScoreAiService creditScoreAiService;
    private TransactionVerificationService transactionVerificationService;
    private AtomicReference<RiskFeatureSnapshot> currentSnapshot;

    /**
     * Mock PythonRiskClient：根据特征返回合理的 fraudProbability
     */
    private PythonRiskClient mockPythonClient() {
        return new PythonRiskClient() {
            @Override
            public RiskPredictResponse predict(RiskPredictRequest request) {
                // 模拟一个合理的模型返回
                float mockFraudProb = 0.10f;  // 默认低风险
                if (request.getReportCount() > 3) {
                    mockFraudProb = 0.85f;
                } else if (request.getRegisterDays() < 7 && request.getTradeCount() > 15) {
                    mockFraudProb = 0.80f;
                } else if (request.getPublicCreditScore() < 60) {
                    mockFraudProb = 0.75f;
                } else if (request.getTransactionAmount() > 500) {
                    mockFraudProb = 0.25f;
                }

                RiskPredictResponse response = new RiskPredictResponse();
                response.setRequestId(request.getRequestId() != null ? request.getRequestId() : "");
                response.setFraudProbability(mockFraudProb);
                response.setModelVersion("mock-v2");
                response.setFeatureCount(4);
                response.setModelInputTensor("[0.0,0.0,0.0,0.0]");
                response.setUsedModelInference(true);
                response.setSuccess(true);
                return response;
            }
        };
    }

    @BeforeEach
    void setUp() {
        creditScoreAiService = new CreditScoreAiService(mockPythonClient());

        currentSnapshot = new AtomicReference<>();
        when(userMapper.findById(1L)).thenReturn(buyer());
        when(productMapper.findById(100L)).thenReturn(product());
        when(riskFeatureSnapshotService.capture(any(User.class), any(Product.class), anyFloat()))
                .thenAnswer(invocation -> currentSnapshot.get());

        transactionVerificationService = new TransactionVerificationService(
                creditScoreAiService,
                riskFeatureSnapshotService,
                userMapper,
                productMapper,
                creditRiskAuditAsyncService,
                creditTransactionRiskEventService,
                orderService
        );
    }

    @Test
    @DisplayName("V3 model service stays reasonable under current V2 action mapping")
    void shouldValidateV3ModelAgainstFixedScenarios() {
        Map<String, TransactionVerificationService.VerificationResult> results = new LinkedHashMap<>();

        results.put("normal_small_amount", evaluate(snapshot(180.0f, 8.0f, 0.0f, 2.0f, 95, 120.0f, true, 92, 5.0f)));
        results.put("normal_high_amount", evaluate(snapshot(180.0f, 8.0f, 0.0f, 2.0f, 95, 900.0f, true, 92, 5.0f)));
        results.put("new_user_small_amount", evaluate(snapshot(2.0f, 1.0f, 0.0f, 2.0f, 88, 120.0f, true, 92, 0.0f)));
        results.put("new_user_high_amount", evaluate(snapshot(2.0f, 1.0f, 0.0f, 2.0f, 88, 900.0f, true, 92, 0.0f)));
        results.put("low_history_high_amount", evaluate(snapshot(120.0f, 2.0f, 0.0f, 2.0f, 88, 900.0f, true, 92, 0.0f)));
        results.put("high_risk_buyer", evaluate(snapshot(2.0f, 18.0f, 4.0f, 24.0f, 45, 900.0f, true, 92, 0.0f)));
        results.put("high_risk_seller", evaluate(snapshot(180.0f, 8.0f, 0.0f, 2.0f, 95, 120.0f, true, 40, 5.0f)));

        results.forEach(this::printScenario);

        TransactionVerificationService.VerificationResult normalSmall = results.get("normal_small_amount");
        TransactionVerificationService.VerificationResult normalHigh = results.get("normal_high_amount");
        TransactionVerificationService.VerificationResult newUserSmall = results.get("new_user_small_amount");
        TransactionVerificationService.VerificationResult newUserHigh = results.get("new_user_high_amount");
        TransactionVerificationService.VerificationResult lowHistoryHigh = results.get("low_history_high_amount");
        TransactionVerificationService.VerificationResult highRiskBuyer = results.get("high_risk_buyer");
        TransactionVerificationService.VerificationResult highRiskSeller = results.get("high_risk_seller");

        assertEquals("PASS", normalSmall.getRiskAction());
        assertEquals("PASS", normalSmall.getRiskReasonCode());

        assertTrue(Arrays.asList("PASS", "CONFIRM").contains(normalHigh.getRiskAction()));
        assertNotEquals("BLOCK", normalHigh.getRiskAction());

        assertTrue(Arrays.asList("PASS", "CONFIRM").contains(newUserSmall.getRiskAction()));
        assertNotEquals("BLOCK", newUserSmall.getRiskAction());

        assertTrue(Arrays.asList("PASS", "CONFIRM").contains(newUserHigh.getRiskAction()));
        assertNotEquals("BLOCK", newUserHigh.getRiskAction());

        assertEquals("CONFIRM", lowHistoryHigh.getRiskAction());
        assertFalse(lowHistoryHigh.isBlocked());

        assertEquals("BLOCK", highRiskBuyer.getRiskAction());
        assertEquals("HIGH_RISK_BUYER", highRiskBuyer.getRiskReasonCode());
        assertTrue(highRiskBuyer.isBlocked());
        assertTrue(highRiskBuyer.getFinalComplianceScore() < 45);

        assertEquals("CONFIRM", highRiskSeller.getRiskAction());
        assertEquals("HIGH_RISK_SELLER", highRiskSeller.getRiskReasonCode());
        assertFalse(highRiskSeller.isBlocked());
    }

    private TransactionVerificationService.VerificationResult evaluate(RiskFeatureSnapshot snapshot) {
        currentSnapshot.set(snapshot);
        return transactionVerificationService.verify(1L, 100L, snapshot.getTransactionAmount());
    }

    private void printScenario(String scenarioName, TransactionVerificationService.VerificationResult result) {
        System.out.println(String.format(
                Locale.US,
                "[V3-MOCK-MODEL] scenario=%s fraudProbability=%.4f creditScore=%d finalComplianceScore=%d complianceConfidence=%d riskAction=%s riskReasonCode=%s riskReasonText=%s usedModelInference=%s featureCount=%d tensor=%s",
                scenarioName,
                result.getFraudProbability(),
                result.getCreditScore(),
                result.getFinalComplianceScore(),
                result.getComplianceConfidence(),
                result.getRiskAction(),
                result.getRiskReasonCode(),
                result.getRiskReasonText(),
                result.isUsedModelInference(),
                result.getOnnxInputFeatureCount(),
                result.getModelInputTensor()
        ));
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
        buyer.setCreditScore(95);
        buyer.setRealName("Test Buyer");
        buyer.setIdCard("420101199001010001");
        buyer.setCreateTime(new Date(System.currentTimeMillis() - 180L * 24 * 60 * 60 * 1000));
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
