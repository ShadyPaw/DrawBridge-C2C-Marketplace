package com.cargoco.controller;

import com.cargoco.service.TransactionVerificationService;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/transaction")
public class TransactionController {

    private final TransactionVerificationService transactionVerificationService;

    public TransactionController(TransactionVerificationService transactionVerificationService) {
        this.transactionVerificationService = transactionVerificationService;
    }

    @Data
    public static class TransactionRequest {
        @NotNull(message = "商品ID不能为空")
        private Long productId;

        @NotNull(message = "交易金额不能为空")
        @Positive(message = "交易金额必须大于0")
        private Float transactionAmount;
    }

    @Data
    public static class CreateOrderRequest {
        @NotNull(message = "商品ID不能为空")
        private Long productId;

        @NotNull(message = "收货地址不能为空")
        private Long addressId;

        private String remark;

        private Boolean riskConfirmed;
    }

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyTransaction(@Valid @RequestBody TransactionRequest request, HttpServletRequest httpServletRequest) {
        Long userId = (Long) httpServletRequest.getAttribute("userId");
        TransactionVerificationService.VerificationResult verificationResult = transactionVerificationService.verify(userId, request.getProductId(), request.getTransactionAmount());

        Map<String, Object> response = buildRiskResponse(verificationResult);
        response.put("creditScore", verificationResult.getCreditScore());
        response.put("fraudProbability", verificationResult.getFraudProbability());
        response.put("aiConfidence", verificationResult.getAiConfidence());
        response.put("staticConfidence", verificationResult.getStaticConfidence());
        response.put("aiWeight", verificationResult.getAiWeight());
        response.put("usedModelInference", verificationResult.isUsedModelInference());
        response.put("registerDays", verificationResult.getRegisterDays());
        response.put("tradeCount", verificationResult.getTradeCount());
        response.put("reportCount", verificationResult.getReportCount());
        response.put("avgReplyHours", verificationResult.getAvgReplyHours());
        response.put("completedTradeCount", verificationResult.getCompletedTradeCount());
        response.put("publicCreditScore", verificationResult.getPublicCreditScore());
        response.put("productId", request.getProductId());
        response.put("sellerCreditScore", verificationResult.getSellerCreditScore());
        response.put("mainRiskFeature", verificationResult.getMainRiskFeature());
        response.put("subRiskFeature", verificationResult.getSubRiskFeature());

        if (verificationResult.getDecisionStatus() == HttpStatus.FORBIDDEN.value()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        }
        if (verificationResult.getDecisionStatus() == HttpStatus.CONFLICT.value()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/create-order")
    public ResponseEntity<Map<String, Object>> createOrder(@Valid @RequestBody CreateOrderRequest request, HttpServletRequest httpServletRequest) {
        Long userId = (Long) httpServletRequest.getAttribute("userId");
        TransactionVerificationService.CreateOrderResult createOrderResult = transactionVerificationService.createOrderWithRisk(
                userId,
                request.getProductId(),
                request.getAddressId(),
                request.getRemark(),
                request.getRiskConfirmed()
        );

        TransactionVerificationService.VerificationResult verificationResult = createOrderResult.getVerificationResult();
        Map<String, Object> response = buildRiskResponse(verificationResult);
        response.put("riskConfirmed", Boolean.TRUE.equals(request.getRiskConfirmed()));

        if (createOrderResult.isCreated()) {
            response.put("code", HttpStatus.OK.value());
            response.put("message", "订单创建成功");
            response.put("riskAction", "PASS");
            response.put("riskReasonCode", "PASS");
            response.put("riskReasonText", "订单已创建，请及时完成支付");
            response.put("order", createOrderResult.getOrderInfo());
            return ResponseEntity.ok(response);
        }
        if (createOrderResult.isConfirmationRequired()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }

    private Map<String, Object> buildRiskResponse(TransactionVerificationService.VerificationResult verificationResult) {
        Map<String, Object> response = new HashMap<>();
        response.put("requestId", verificationResult.getRequestId());
        response.put("code", verificationResult.getDecisionStatus());
        response.put("message", verificationResult.getDecisionMessage());
        response.put("riskLevel", verificationResult.getRiskLevel());
        response.put("complianceConfidence", verificationResult.getFinalComplianceScore());
        response.put("decisionReason", verificationResult.getDecisionReason());
        response.put("riskAction", verificationResult.getRiskAction());
        response.put("riskReasonCode", verificationResult.getRiskReasonCode());
        response.put("riskReasonText", verificationResult.getRiskReasonText());
        return response;
    }
}
