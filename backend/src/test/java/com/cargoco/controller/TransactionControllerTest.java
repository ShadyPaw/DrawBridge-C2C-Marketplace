package com.cargoco.controller;

import com.cargoco.entity.OrderInfo;
import com.cargoco.service.TransactionVerificationService;
import com.cargoco.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class TransactionControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private TransactionVerificationService transactionVerificationService;

    private static final String VERIFY_URL = "/api/transaction/verify";
    private static final String CREATE_ORDER_URL = "/api/transaction/create-order";

    private HttpHeaders createHeaders() {
        String token = jwtUtil.generateToken(1L, "testUser", 0);
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        return headers;
    }

    private TransactionVerificationService.VerificationResult mockVerificationResult(
            int creditScore,
            int finalComplianceScore,
            String riskLevel,
            float fraudProbability,
            float aiConfidence,
            float staticConfidence,
            float aiWeight,
            boolean usedModelInference,
            String requestId,
            int decisionStatus,
            String decisionReason,
            String decisionMessage,
            boolean blocked,
            float registerDays,
            float tradeCount,
            float reportCount,
            float avgReplyHours,
            float completedTradeCount,
            int publicCreditScore,
            int sellerCreditScore,
            String mainRiskFeature,
            String subRiskFeature,
            String modelInputTensor,
            String riskAction,
            String riskReasonCode,
            String riskReasonText) {
        return new TransactionVerificationService.VerificationResult(
                creditScore,
                finalComplianceScore,
                riskLevel,
                fraudProbability,
                aiConfidence,
                staticConfidence,
                aiWeight,
                usedModelInference,
                requestId,
                decisionStatus,
                decisionReason,
                decisionMessage,
                blocked,
                registerDays,
                tradeCount,
                reportCount,
                avgReplyHours,
                completedTradeCount,
                publicCreditScore,
                sellerCreditScore,
                mainRiskFeature,
                subRiskFeature,
                modelInputTensor,
                riskAction,
                riskReasonCode,
                riskReasonText
        );
    }

    @Test
    @DisplayName("规则A: 买家高危时返回403")
    public void testRuleA_BuyerHighRisk() {
        when(transactionVerificationService.verify(anyLong(), anyLong(), anyFloat()))
                .thenReturn(mockVerificationResult(50, 50, "HIGH", 0.90f, 0.10f, 0.95f, 0.80f, true, "req-a", 403,
                        "HIGH_RISK_BUYER", "当前账号存在较高交易风险，暂时无法完成本次交易。", true,
                        2f, 1f, 10f, 15f, 0f, 40, 100, "HighReport", "RecentSignals", "[1,2,3]",
                        "BLOCK", "HIGH_RISK_BUYER", "当前账号存在较高交易风险，暂时无法完成本次交易"));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("transactionAmount", 100.0f);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(VERIFY_URL, entity, Map.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("req-a", response.getBody().get("requestId"));
        assertEquals("HIGH", response.getBody().get("riskLevel"));
        assertEquals("BLOCK", response.getBody().get("riskAction"));
        assertEquals("HIGH_RISK_BUYER", response.getBody().get("riskReasonCode"));
    }

    @Test
    @DisplayName("规则B: 卖家高危时返回409")
    public void testRuleB_SellerHighRisk() {
        when(transactionVerificationService.verify(anyLong(), anyLong(), anyFloat()))
                .thenReturn(mockVerificationResult(90, 90, "LOW", 0.10f, 0.90f, 0.95f, 0.40f, true, "req-b", 409,
                        "HIGH_RISK_SELLER", "该卖家当前风险较高，请谨慎确认交易信息。", true,
                        90f, 8f, 0f, 1f, 3f, 95, 40, "LowSellerCredit", "TrustedHistory", "[1,2,3]",
                        "CONFIRM", "HIGH_RISK_SELLER", "该卖家当前风险较高，请谨慎确认交易信息"));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("transactionAmount", 100.0f);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(VERIFY_URL, entity, Map.class);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("req-b", response.getBody().get("requestId"));
        assertEquals("CONFIRM", response.getBody().get("riskAction"));
        assertEquals("HIGH_RISK_SELLER", response.getBody().get("riskReasonCode"));
    }

    @Test
    @DisplayName("规则C: 中风险大额交易时返回403")
    public void testRuleC_BuyerLimitedAmount() {
        when(transactionVerificationService.verify(anyLong(), anyLong(), anyFloat()))
                .thenReturn(mockVerificationResult(70, 70, "MEDIUM", 0.45f, 0.55f, 0.75f, 0.70f, true, "req-c", 403,
                        "MID_RISK_AMOUNT_LIMIT", "当前交易金额超过账号可承受的安全限额。", true,
                        20f, 4f, 2f, 6f, 0f, 70, 90, "ModelBlend", "HighAmount", "[1,2,3]",
                        "BLOCK", "MID_RISK_AMOUNT_LIMIT", "当前交易金额超过账号可承受的安全限额"));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("transactionAmount", 900.0f);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(VERIFY_URL, entity, Map.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("req-c", response.getBody().get("requestId"));
        assertEquals("MID_RISK_AMOUNT_LIMIT", response.getBody().get("riskReasonCode"));
        assertEquals("MEDIUM", response.getBody().get("riskLevel"));
    }

    @Test
    @DisplayName("规则D: 低风险交易正常放行")
    public void testRuleD_SafePass() {
        when(transactionVerificationService.verify(anyLong(), anyLong(), anyFloat()))
                .thenReturn(mockVerificationResult(90, 90, "LOW", 0.10f, 0.90f, 0.95f, 0.40f, true, "req-d", 200,
                        "PASS", "交易校验通过。", false,
                        90f, 8f, 0f, 1f, 3f, 95, 90, "ModelBlend", "TrustedHistory", "[1,2,3]",
                        "PASS", "PASS", "交易校验通过"));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("transactionAmount", 100.0f);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(VERIFY_URL, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("交易校验通过。", response.getBody().get("message"));
        assertNotNull(response.getBody().get("requestId"));
        assertEquals("PASS", response.getBody().get("riskAction"));
    }

    @Test
    @DisplayName("新链路: 买家高危时返回403且不创建订单")
    public void testCreateOrder_BuyerHighRisk() {
        TransactionVerificationService.VerificationResult verificationResult =
                mockVerificationResult(50, 50, "HIGH", 0.90f, 0.10f, 0.95f, 0.80f, true, "req-co-a", 403,
                        "HIGH_RISK_BUYER", "当前账号存在较高交易风险，暂时无法完成本次交易。", true,
                        2f, 1f, 10f, 15f, 0f, 40, 100, "HighReport", "RecentSignals", "[1,2,3]",
                        "BLOCK", "HIGH_RISK_BUYER", "当前账号存在较高交易风险，暂时无法完成本次交易");
        when(transactionVerificationService.createOrderWithRisk(anyLong(), anyLong(), anyLong(), anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TransactionVerificationService.CreateOrderResult(verificationResult, null, false, false));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("addressId", 10L);
        request.put("remark", "test");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(CREATE_ORDER_URL, entity, Map.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("req-co-a", response.getBody().get("requestId"));
        assertNull(response.getBody().get("order"));
        assertEquals("BLOCK", response.getBody().get("riskAction"));
    }

    @Test
    @DisplayName("新链路: 未实名用户下单时返回REAL_NAME_REQUIRED")
    public void testCreateOrder_RealNameRequired() {
        TransactionVerificationService.VerificationResult verificationResult =
                mockVerificationResult(88, 88, "HIGH", 0.0f, 0.0f, 0.0f, 0.0f, false, "req-real", 403,
                        "REAL_NAME_REQUIRED", "请先完成实名认证后再进行交易", true,
                        0f, 0f, 0f, 0f, 0f, 88, 95, "RealNameRequired", "PreCheck", "[]",
                        "BLOCK", "REAL_NAME_REQUIRED", "请先完成实名认证后再进行交易");
        when(transactionVerificationService.createOrderWithRisk(anyLong(), anyLong(), anyLong(), anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TransactionVerificationService.CreateOrderResult(verificationResult, null, false, false));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("addressId", 10L);
        request.put("remark", "test");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(CREATE_ORDER_URL, entity, Map.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("REAL_NAME_REQUIRED", response.getBody().get("riskReasonCode"));
        assertEquals("请先完成实名认证后再进行交易", response.getBody().get("riskReasonText"));
    }

    @Test
    @DisplayName("新链路: 买家中风险大额交易返回403且不创建订单")
    public void testCreateOrder_BuyerLimitedAmount() {
        TransactionVerificationService.VerificationResult verificationResult =
                mockVerificationResult(70, 70, "MEDIUM", 0.45f, 0.55f, 0.75f, 0.70f, true, "req-co-b", 403,
                        "MID_RISK_AMOUNT_LIMIT", "当前交易金额超过账号可承受的安全限额。", true,
                        20f, 4f, 2f, 6f, 0f, 70, 90, "ModelBlend", "HighAmount", "[1,2,3]",
                        "BLOCK", "MID_RISK_AMOUNT_LIMIT", "当前交易金额超过账号可承受的安全限额");
        when(transactionVerificationService.createOrderWithRisk(anyLong(), anyLong(), anyLong(), anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TransactionVerificationService.CreateOrderResult(verificationResult, null, false, false));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("addressId", 10L);
        request.put("remark", "test");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(CREATE_ORDER_URL, entity, Map.class);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("MID_RISK_AMOUNT_LIMIT", response.getBody().get("riskReasonCode"));
        assertNull(response.getBody().get("order"));
    }

    @Test
    @DisplayName("新链路: 卖家高危首次返回409且不创建订单")
    public void testCreateOrder_SellerHighRiskFirstAttempt() {
        TransactionVerificationService.VerificationResult verificationResult =
                mockVerificationResult(90, 90, "LOW", 0.10f, 0.90f, 0.95f, 0.40f, true, "req-co-c", 409,
                        "HIGH_RISK_SELLER", "该卖家当前风险较高，请谨慎确认交易信息。", true,
                        90f, 8f, 0f, 1f, 3f, 95, 40, "LowSellerCredit", "TrustedHistory", "[1,2,3]",
                        "CONFIRM", "HIGH_RISK_SELLER", "该卖家当前风险较高，请谨慎确认交易信息");
        when(transactionVerificationService.createOrderWithRisk(anyLong(), anyLong(), anyLong(), anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TransactionVerificationService.CreateOrderResult(verificationResult, null, false, true));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("addressId", 10L);
        request.put("remark", "test");
        request.put("riskConfirmed", false);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(CREATE_ORDER_URL, entity, Map.class);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("HIGH_RISK_SELLER", response.getBody().get("riskReasonCode"));
        assertNull(response.getBody().get("order"));
    }

    @Test
    @DisplayName("新链路: 卖家高危确认后允许创建订单")
    public void testCreateOrder_SellerHighRiskConfirmed() {
        TransactionVerificationService.VerificationResult verificationResult =
                mockVerificationResult(90, 90, "LOW", 0.10f, 0.90f, 0.95f, 0.40f, true, "req-co-d", 200,
                        "PASS", "订单创建成功", false,
                        90f, 8f, 0f, 1f, 3f, 95, 40, "LowSellerCredit", "TrustedHistory", "[1,2,3]",
                        "PASS", "PASS", "订单已创建，请及时完成支付");
        OrderInfo order = new OrderInfo();
        order.setId(888L);
        order.setProductId(100L);
        when(transactionVerificationService.createOrderWithRisk(anyLong(), anyLong(), anyLong(), anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TransactionVerificationService.CreateOrderResult(verificationResult, order, true, false));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("addressId", 10L);
        request.put("remark", "test");
        request.put("riskConfirmed", true);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(CREATE_ORDER_URL, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("req-co-d", response.getBody().get("requestId"));
        assertEquals(200, response.getBody().get("code"));
        assertEquals("PASS", response.getBody().get("riskAction"));
        assertNotNull(response.getBody().get("order"));
    }

    @Test
    @DisplayName("新链路: 普通安全交易直接创建订单")
    public void testCreateOrder_SafePass() {
        TransactionVerificationService.VerificationResult verificationResult =
                mockVerificationResult(92, 92, "LOW", 0.08f, 0.92f, 0.95f, 0.40f, true, "req-co-e", 200,
                        "PASS", "订单创建成功", false,
                        120f, 4f, 0f, 2f, 5f, 95, 96, "ModelBlend", "TrustedHistory", "[1,2,3]",
                        "PASS", "PASS", "订单已创建，请及时完成支付");
        OrderInfo order = new OrderInfo();
        order.setId(889L);
        order.setProductId(100L);
        when(transactionVerificationService.createOrderWithRisk(anyLong(), anyLong(), anyLong(), anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new TransactionVerificationService.CreateOrderResult(verificationResult, order, true, false));

        Map<String, Object> request = new HashMap<>();
        request.put("productId", 100L);
        request.put("addressId", 10L);
        request.put("remark", "test");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity(CREATE_ORDER_URL, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("req-co-e", response.getBody().get("requestId"));
        assertEquals(200, response.getBody().get("code"));
        assertNotNull(response.getBody().get("order"));
    }
}
