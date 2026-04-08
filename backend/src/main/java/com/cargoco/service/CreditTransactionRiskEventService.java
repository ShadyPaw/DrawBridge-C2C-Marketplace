package com.cargoco.service;

import com.cargoco.entity.CreditTransactionRiskEvent;
import com.cargoco.mapper.CreditTransactionRiskEventMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CreditTransactionRiskEventService {

    private static final Logger log = LoggerFactory.getLogger(CreditTransactionRiskEventService.class);
    private static final int DEFAULT_RECENT_LIMIT = 20;
    private static final int MAX_RECENT_LIMIT = 100;

    private final CreditTransactionRiskEventMapper creditTransactionRiskEventMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CreditTransactionRiskEventService(CreditTransactionRiskEventMapper creditTransactionRiskEventMapper) {
        this.creditTransactionRiskEventMapper = creditTransactionRiskEventMapper;
    }

    public void recordFinalEvent(Long userId,
                                 Long counterpartyUserId,
                                 Long orderId,
                                 Long productId,
                                 String userRole,
                                 String sceneCode,
                                 Float transactionAmount,
                                 TransactionVerificationService.VerificationResult verificationResult) {
        if (verificationResult == null) {
            return;
        }

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    safePersist(userId, counterpartyUserId, orderId, productId, userRole, sceneCode, transactionAmount, verificationResult);
                }
            });
            return;
        }

        safePersist(userId, counterpartyUserId, orderId, productId, userRole, sceneCode, transactionAmount, verificationResult);
    }

    public List<CreditTransactionRiskEvent> findRecentByUserId(Long userId, Integer limit) {
        if (userId == null) {
            return Collections.emptyList();
        }

        int safeLimit = DEFAULT_RECENT_LIMIT;
        if (limit != null && limit > 0) {
            safeLimit = Math.min(limit, MAX_RECENT_LIMIT);
        }
        return creditTransactionRiskEventMapper.findRecentByUserId(userId, safeLimit);
    }

    public CreditTransactionRiskEvent findLatestByOrderId(Long orderId) {
        if (orderId == null) {
            return null;
        }
        return creditTransactionRiskEventMapper.findLatestByOrderId(orderId);
    }

    private void safePersist(Long userId,
                             Long counterpartyUserId,
                             Long orderId,
                             Long productId,
                             String userRole,
                             String sceneCode,
                             Float transactionAmount,
                             TransactionVerificationService.VerificationResult verificationResult) {
        try {
            persist(userId, counterpartyUserId, orderId, productId, userRole, sceneCode, transactionAmount, verificationResult);
        } catch (Exception e) {
            log.error(
                    "Failed to persist final transaction risk event. userId={}, counterpartyUserId={}, productId={}, orderId={}, requestId={}, riskAction={}, onnxInputFeatureCount={}",
                    userId,
                    counterpartyUserId,
                    productId,
                    orderId,
                    verificationResult.getRequestId(),
                    verificationResult.getRiskAction(),
                    verificationResult.getOnnxInputFeatureCount(),
                    e
            );
        }
    }

    private void persist(Long userId,
                         Long counterpartyUserId,
                         Long orderId,
                         Long productId,
                         String userRole,
                         String sceneCode,
                         Float transactionAmount,
                         TransactionVerificationService.VerificationResult verificationResult) {
        CreditTransactionRiskEvent event = new CreditTransactionRiskEvent();
        event.setUserId(userId);
        event.setCounterpartyUserId(counterpartyUserId);
        event.setOrderId(orderId);
        event.setProductId(productId);
        event.setUserRole(userRole);
        event.setSceneCode(sceneCode);
        event.setFinalComplianceScore(verificationResult.getFinalComplianceScore());
        event.setRiskAction(verificationResult.getRiskAction());
        event.setRiskReasonCode(verificationResult.getRiskReasonCode());
        event.setRiskReasonText(verificationResult.getRiskReasonText());
        event.setFraudProbability(verificationResult.getFraudProbability());
        event.setAiRawScore(verificationResult.getAiRawScore());
        event.setAiWeight(verificationResult.getAiWeight());
        event.setUsedModelInference(verificationResult.isUsedModelInference());
        event.setRequestId(verificationResult.getRequestId());
        event.setRiskLevel(verificationResult.getRiskLevel());
        event.setFeatureSnapshotJson(buildFeatureSnapshotJson(transactionAmount, verificationResult));
        creditTransactionRiskEventMapper.insert(event);
    }

    private String buildFeatureSnapshotJson(Float transactionAmount,
                                            TransactionVerificationService.VerificationResult verificationResult) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("registerDays", verificationResult.getRegisterDays());
        snapshot.put("tradeCount", verificationResult.getTradeCount());
        snapshot.put("reportCount", verificationResult.getReportCount());
        snapshot.put("transactionAmount", transactionAmount);
        snapshot.put("publicCreditScore", verificationResult.getPublicCreditScore());
        snapshot.put("avgReplyHours", verificationResult.getAvgReplyHours());
        snapshot.put("completedTradeCount", verificationResult.getCompletedTradeCount());
        snapshot.put("sellerCreditScore", verificationResult.getSellerCreditScore());
        snapshot.put("realNameVerified", verificationResult.isRealNameVerified());
        snapshot.put("mainRiskFeature", verificationResult.getMainRiskFeature());
        snapshot.put("subRiskFeature", verificationResult.getSubRiskFeature());
        snapshot.put("onnxInputFeatureCount", verificationResult.getOnnxInputFeatureCount());
        snapshot.put("modelInputTensor", verificationResult.getModelInputTensor());
        snapshot.put("modelFeatures", verificationResult.getModelFeatures());
        snapshot.put("compensatedFeatures", verificationResult.getCompensatedFeatures());

        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize final transaction risk feature snapshot. requestId={}", verificationResult.getRequestId(), e);
            return "{}";
        }
    }
}
