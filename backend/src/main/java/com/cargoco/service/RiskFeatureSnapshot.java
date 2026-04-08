package com.cargoco.service;

/**
 * 交易风控统一特征快照。
 * 这里只承载当前交易校验链路需要的实时特征，不承载训练样本语义。
 */
public class RiskFeatureSnapshot {

    private final float registerDays;
    private final float tradeCount;
    private final float reportCount;
    private final float avgReplyHours;
    private final int publicCreditScore;
    private final float transactionAmount;
    private final boolean realNameVerified;
    private final int sellerCreditScore;
    private final float completedTradeCount;
    private final boolean demoParticipant;

    public RiskFeatureSnapshot(float registerDays,
                               float tradeCount,
                               float reportCount,
                               float avgReplyHours,
                               int publicCreditScore,
                               float transactionAmount,
                               boolean realNameVerified,
                               int sellerCreditScore,
                               float completedTradeCount,
                               boolean demoParticipant) {
        this.registerDays = registerDays;
        this.tradeCount = tradeCount;
        this.reportCount = reportCount;
        this.avgReplyHours = avgReplyHours;
        this.publicCreditScore = publicCreditScore;
        this.transactionAmount = transactionAmount;
        this.realNameVerified = realNameVerified;
        this.sellerCreditScore = sellerCreditScore;
        this.completedTradeCount = completedTradeCount;
        this.demoParticipant = demoParticipant;
    }

    public float getRegisterDays() {
        return registerDays;
    }

    public float getTradeCount() {
        return tradeCount;
    }

    public float getReportCount() {
        return reportCount;
    }

    public float getAvgReplyHours() {
        return avgReplyHours;
    }

    public int getPublicCreditScore() {
        return publicCreditScore;
    }

    public float getTransactionAmount() {
        return transactionAmount;
    }

    public boolean isRealNameVerified() {
        return realNameVerified;
    }

    public int getSellerCreditScore() {
        return sellerCreditScore;
    }

    public float getCompletedTradeCount() {
        return completedTradeCount;
    }

    public boolean isDemoParticipant() {
        return demoParticipant;
    }

    public boolean isTrainingSampleEligible() {
        return !demoParticipant;
    }
}
