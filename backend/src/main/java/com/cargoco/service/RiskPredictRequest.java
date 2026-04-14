package com.cargoco.service;

import lombok.Data;

/**
 * Python 风控推理请求 DTO
 * 与 Python 侧 schemas.RiskPredictRequest 字段对齐
 */
@Data
public class RiskPredictRequest {

    private String requestId;
    private float registerDays;
    private float tradeCount;
    private float reportCount;
    private float avgReplyHours;
    private int publicCreditScore;
    private float transactionAmount;
    private float completedTradeCount;
    private int sellerCreditScore;
    private boolean realNameVerified;

    /**
     * 从 RiskFeatureSnapshot 快速构建请求对象
     */
    public static RiskPredictRequest fromSnapshot(String requestId, RiskFeatureSnapshot snapshot) {
        RiskPredictRequest req = new RiskPredictRequest();
        req.setRequestId(requestId);
        req.setRegisterDays(snapshot.getRegisterDays());
        req.setTradeCount(snapshot.getTradeCount());
        req.setReportCount(snapshot.getReportCount());
        req.setAvgReplyHours(snapshot.getAvgReplyHours());
        req.setPublicCreditScore(snapshot.getPublicCreditScore());
        req.setTransactionAmount(snapshot.getTransactionAmount());
        req.setCompletedTradeCount(snapshot.getCompletedTradeCount());
        req.setSellerCreditScore(snapshot.getSellerCreditScore());
        req.setRealNameVerified(snapshot.isRealNameVerified());
        return req;
    }

    /**
     * 从独立参数构建请求（供 RiskInferenceService 等旧入口使用）
     */
    public static RiskPredictRequest of(String requestId,
                                         float registerDays,
                                         float productCount,
                                         float reportCount,
                                         float transactionAmount) {
        RiskPredictRequest req = new RiskPredictRequest();
        req.setRequestId(requestId != null ? requestId : "");
        req.setRegisterDays(registerDays);
        req.setTradeCount(productCount);
        req.setReportCount(reportCount);
        req.setAvgReplyHours(6.0f);
        req.setPublicCreditScore(100);
        req.setTransactionAmount(transactionAmount);
        req.setCompletedTradeCount(0);
        req.setSellerCreditScore(100);
        req.setRealNameVerified(true);
        return req;
    }
}
