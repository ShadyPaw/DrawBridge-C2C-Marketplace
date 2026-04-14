package com.cargoco.service;

import com.cargoco.entity.CreditRecord;
import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.entity.User;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class TransactionVerificationService {

    private static final Integer PRODUCT_STATUS_ON_SALE = 1;
    private static final float NEW_ACCOUNT_DAYS_THRESHOLD = 7.0f;
    private static final float LOW_HISTORY_THRESHOLD = 0.0f;
    private static final float HIGH_AMOUNT_THRESHOLD = 500.0f;
    private static final int BLOCK_SCORE_THRESHOLD = 45;
    private static final int PASS_THRESHOLD = 80;
    private static final int REVIEW_THRESHOLD = 60;
    private static final int RECORD_TYPE_AI_VERIFY = 1;
    private static final int CHANGE_TYPE_RISK_AUDIT = 7;
    private static final String USER_ROLE_BUYER = "BUYER";
    private static final String SCENE_CODE_TRANSACTION_CREATE_ORDER_FINAL = "TRANSACTION_CREATE_ORDER_FINAL";

    private static final Logger log = LoggerFactory.getLogger(TransactionVerificationService.class);

    private final CreditScoreAiService creditScoreAiService;
    private final RiskFeatureSnapshotService riskFeatureSnapshotService;
    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final CreditRiskAuditAsyncService creditRiskAuditAsyncService;
    private final CreditTransactionRiskEventService creditTransactionRiskEventService;
    private final OrderService orderService;

    public TransactionVerificationService(CreditScoreAiService creditScoreAiService,
                                          RiskFeatureSnapshotService riskFeatureSnapshotService,
                                          UserMapper userMapper,
                                          ProductMapper productMapper,
                                          CreditRiskAuditAsyncService creditRiskAuditAsyncService,
                                          CreditTransactionRiskEventService creditTransactionRiskEventService,
                                          OrderService orderService) {
        this.creditScoreAiService = creditScoreAiService;
        this.riskFeatureSnapshotService = riskFeatureSnapshotService;
        this.userMapper = userMapper;
        this.productMapper = productMapper;
        this.creditRiskAuditAsyncService = creditRiskAuditAsyncService;
        this.creditTransactionRiskEventService = creditTransactionRiskEventService;
        this.orderService = orderService;
    }

    @Data
    @AllArgsConstructor
    public static class VerificationResult {
        private int creditScore;
        private int aiRawScore;
        private int finalComplianceScore;
        private String riskLevel;
        private float fraudProbability;
        private float aiConfidence;
        private float staticConfidence;
        private float aiWeight;
        private float mechanismCompensationDelta;
        private boolean usedModelInference;
        private String requestId;
        private int decisionStatus;
        private String decisionReason;
        private String decisionMessage;
        private boolean blocked;
        private float registerDays;
        private float tradeCount;
        private float reportCount;
        private float avgReplyHours;
        private float completedTradeCount;
        private int publicCreditScore;
        private int sellerCreditScore;
        private boolean realNameVerified;
        private boolean demoParticipant;
        private String mainRiskFeature;
        private String subRiskFeature;
        private int onnxInputFeatureCount;
        private String modelInputTensor;
        private String modelFeatures;
        private String compensatedFeatures;
        private String riskAction;
        private String riskReasonCode;
        private String riskReasonText;

        public VerificationResult(int creditScore,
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
            this(
                    creditScore,
                    finalComplianceScore,
                    finalComplianceScore,
                    riskLevel,
                    fraudProbability,
                    aiConfidence,
                    staticConfidence,
                    aiWeight,
                    0.0f,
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
                    true,
                    false,
                    mainRiskFeature,
                    subRiskFeature,
                    0,
                    modelInputTensor,
                    "unknown",
                    "unknown",
                    riskAction,
                    riskReasonCode,
                    riskReasonText
            );
        }

        public int getComplianceConfidence() {
            return finalComplianceScore;
        }
    }

    @Data
    @AllArgsConstructor
    public static class CreateOrderResult {
        private VerificationResult verificationResult;
        private OrderInfo orderInfo;
        private boolean created;
        private boolean confirmationRequired;
    }

    @Transactional(readOnly = true)
    public VerificationResult verify(Long userId, Long productId, Float transactionAmount) {
        if (userId == null) {
            throw new RuntimeException("未获取到当前登录用户");
        }
        if (productId == null) {
            throw new RuntimeException("商品ID不能为空");
        }
        if (transactionAmount == null || transactionAmount <= 0) {
            throw new RuntimeException("交易金额必须大于0");
        }

        User buyer = userMapper.findById(userId);
        if (buyer == null) {
            throw new RuntimeException("当前用户不存在");
        }

        Product product = productMapper.findById(productId);
        if (product == null) {
            throw new RuntimeException("商品不存在或已删除");
        }
        if (userId.equals(product.getUserId())) {
            throw new RuntimeException("不能购买自己发布的商品");
        }
        if (!PRODUCT_STATUS_ON_SALE.equals(product.getProductStatus())) {
            throw new RuntimeException("当前商品不处于可购买状态");
        }

        String requestId = UUID.randomUUID().toString();
        RiskFeatureSnapshot snapshot = riskFeatureSnapshotService.capture(buyer, product, transactionAmount);

        if (!snapshot.isRealNameVerified()) {
            VerificationResult result = buildRealNameRequiredResult(requestId, snapshot);
            CreditRecord auditRecord = buildRiskAuditRecord(product, userId, transactionAmount, result);
            creditRiskAuditAsyncService.recordRiskAudit(auditRecord, requestId);
            return result;
        }

        CreditScoreAiService.RiskAssessment riskAssessment = creditScoreAiService.assessRisk(requestId, snapshot);

        Decision decision = riskAssessment.isUsedModelInference()
                ? decide(riskAssessment.getFinalComplianceScore(), snapshot)
                : degradedConfirmDecision(requestId);
        String riskLevel = mapRiskLevel(riskAssessment.getFinalComplianceScore());
        String mainRiskFeature = detectMainRiskFeature(
                snapshot.getReportCount(),
                snapshot.getRegisterDays(),
                snapshot.getAvgReplyHours(),
                snapshot.getPublicCreditScore(),
                snapshot.getSellerCreditScore(),
                decision.reasonCode
        );
        String subRiskFeature = detectSubRiskFeature(
                snapshot.getCompletedTradeCount(),
                snapshot.getTransactionAmount(),
                snapshot.getTradeCount(),
                riskAssessment.getAiWeight()
        );

        VerificationResult result = new VerificationResult(
                riskAssessment.getFinalComplianceScore(),
                riskAssessment.getAiRawScore(),
                riskAssessment.getFinalComplianceScore(),
                riskLevel,
                riskAssessment.getFraudProbability(),
                riskAssessment.getAiConfidence(),
                riskAssessment.getStaticConfidence(),
                riskAssessment.getAiWeight(),
                riskAssessment.getMechanismCompensationDelta(),
                riskAssessment.isUsedModelInference(),
                requestId,
                decision.status,
                decision.reasonCode,
                decision.message,
                decision.status == 403,
                snapshot.getRegisterDays(),
                snapshot.getTradeCount(),
                snapshot.getReportCount(),
                snapshot.getAvgReplyHours(),
                snapshot.getCompletedTradeCount(),
                snapshot.getPublicCreditScore(),
                snapshot.getSellerCreditScore(),
                snapshot.isRealNameVerified(),
                snapshot.isDemoParticipant(),
                mainRiskFeature,
                subRiskFeature,
                riskAssessment.getOnnxInputFeatureCount(),
                riskAssessment.getModelInputTensor(),
                riskAssessment.getModelFeatures(),
                riskAssessment.getCompensatedFeatures(),
                decision.action,
                decision.reasonCode,
                decision.reasonText
        );

        CreditRecord auditRecord = buildRiskAuditRecord(product, userId, transactionAmount, result);
        creditRiskAuditAsyncService.recordRiskAudit(auditRecord, requestId);
        return result;
    }

    @Transactional
    public CreateOrderResult createOrderWithRisk(Long userId,
                                                 Long productId,
                                                 Long addressId,
                                                 String remark,
                                                 Boolean riskConfirmed) {
        Product product = productMapper.findById(productId);
        if (product == null) {
            throw new RuntimeException("商品不存在或已删除");
        }
        if (product.getPrice() == null) {
            throw new RuntimeException("商品价格异常");
        }

        Float transactionAmount = product.getPrice().floatValue();
        VerificationResult verificationResult = verify(userId, productId, transactionAmount);
        if (verificationResult.getDecisionStatus() == 403) {
            recordFinalTransactionRiskEventSafely(userId, product, null, transactionAmount, verificationResult);
            return new CreateOrderResult(verificationResult, null, false, false);
        }
        if (verificationResult.getDecisionStatus() == 409 && !Boolean.TRUE.equals(riskConfirmed)) {
            recordFinalTransactionRiskEventSafely(userId, product, null, transactionAmount, verificationResult);
            return new CreateOrderResult(verificationResult, null, false, true);
        }

        OrderInfo order = new OrderInfo();
        order.setProductId(productId);
        order.setBuyerId(userId);
        order.setAddressId(addressId);
        order.setRemark(remark);

        OrderInfo createdOrder = orderService.createOrder(order);
        VerificationResult successResult = asPassResult(verificationResult);
        recordFinalTransactionRiskEventSafely(userId, product, createdOrder, transactionAmount, successResult);
        return new CreateOrderResult(successResult, createdOrder, true, false);
    }

    private VerificationResult buildRealNameRequiredResult(String requestId, RiskFeatureSnapshot snapshot) {
        return new VerificationResult(
                snapshot.getPublicCreditScore(),
                0,
                snapshot.getPublicCreditScore(),
                "HIGH",
                0.0f,
                0.0f,
                0.0f,
                0.0f,
                0.0f,
                false,
                requestId,
                403,
                "REAL_NAME_REQUIRED",
                "请先完成实名认证后再进行交易",
                true,
                snapshot.getRegisterDays(),
                snapshot.getTradeCount(),
                snapshot.getReportCount(),
                snapshot.getAvgReplyHours(),
                snapshot.getCompletedTradeCount(),
                snapshot.getPublicCreditScore(),
                snapshot.getSellerCreditScore(),
                false,
                snapshot.isDemoParticipant(),
                "RealNameRequired",
                "PreCheck",
                0,
                "[]",
                "none",
                "none",
                "BLOCK",
                "REAL_NAME_REQUIRED",
                "请先完成实名认证后再进行交易"
        );
    }

    private VerificationResult asPassResult(VerificationResult source) {
        return new VerificationResult(
                source.getCreditScore(),
                source.getAiRawScore(),
                source.getFinalComplianceScore(),
                source.getRiskLevel(),
                source.getFraudProbability(),
                source.getAiConfidence(),
                source.getStaticConfidence(),
                source.getAiWeight(),
                source.getMechanismCompensationDelta(),
                source.isUsedModelInference(),
                source.getRequestId(),
                200,
                "PASS",
                "订单创建成功",
                false,
                source.getRegisterDays(),
                source.getTradeCount(),
                source.getReportCount(),
                source.getAvgReplyHours(),
                source.getCompletedTradeCount(),
                source.getPublicCreditScore(),
                source.getSellerCreditScore(),
                source.isRealNameVerified(),
                source.isDemoParticipant(),
                source.getMainRiskFeature(),
                source.getSubRiskFeature(),
                source.getOnnxInputFeatureCount(),
                source.getModelInputTensor(),
                source.getModelFeatures(),
                source.getCompensatedFeatures(),
                "PASS",
                "PASS",
                "订单已创建，请及时完成支付"
        );
    }

    private Decision decide(int complianceConfidence,
                            int sellerCreditScore,
                            float transactionAmount,
                            float registerDays,
                            float completedOrderCount) {
        if (complianceConfidence < REVIEW_THRESHOLD) {
            if (registerDays < 7.0f) {
                return new Decision(403, "BLOCK", "NEW_ACCOUNT", "当前账号注册时间较短，暂时无法完成本次交易", "当前账号注册时间较短，暂时无法完成本次交易。");
            }
            if (completedOrderCount <= 0.0f) {
                return new Decision(403, "BLOCK", "LOW_HISTORY", "当前账号历史交易记录较少，暂时无法完成本次交易", "当前账号历史交易记录较少，暂时无法完成本次交易。");
            }
            return new Decision(403, "BLOCK", "HIGH_RISK_BUYER", "当前账号存在较高交易风险，暂时无法完成本次交易", "当前账号存在较高交易风险，暂时无法完成本次交易。");
        }
        if (complianceConfidence < PASS_THRESHOLD && transactionAmount > 500.0f) {
            return new Decision(403, "BLOCK", "MID_RISK_AMOUNT_LIMIT", "当前交易金额超过账号可承受的安全限额", "当前交易金额超过账号可承受的安全限额。");
        }
        if (sellerCreditScore < REVIEW_THRESHOLD) {
            return new Decision(409, "CONFIRM", "HIGH_RISK_SELLER", "该卖家当前风险较高，请谨慎确认交易信息", "该卖家当前风险较高，请谨慎确认交易信息。");
        }
        return new Decision(200, "PASS", "PASS", "交易校验通过", "交易校验通过。");
    }

    /*
     * 风控动作映射 V2：
     * 1. 模型层输出 aiRawScore / fraudProbability，不直接映射业务动作。
     * 2. 机制融合层输出 finalComplianceScore，业务动作统一在此处落地。
     * 3. BLOCK 仅允许 REAL_NAME_REQUIRED，或 finalComplianceScore < 45 且命中硬坏信号的 HIGH_RISK_BUYER。
     * 4. NEW_ACCOUNT / LOW_HISTORY / HIGH_AMOUNT 只作为解释性或放大性信号，不再单独触发 BLOCK。
     */
    private Decision decide(int finalComplianceScore, RiskFeatureSnapshot snapshot) {
        boolean newAccount = isNewAccount(snapshot);
        boolean lowHistory = isLowHistory(snapshot);
        boolean highAmount = isHighAmount(snapshot);
        boolean highRiskSeller = isHighRiskSeller(snapshot);
        boolean hardBadSignal = hasHardBadSignal(snapshot);

        if (finalComplianceScore < BLOCK_SCORE_THRESHOLD && hardBadSignal) {
            return blockDecision(
                    "HIGH_RISK_BUYER",
                    "当前账号存在较高交易风险，暂时无法完成本次交易",
                    "当前账号存在较高交易风险，暂时无法完成本次交易。"
            );
        }

        if (highRiskSeller) {
            return confirmDecision(
                    "HIGH_RISK_SELLER",
                    "该卖家当前风险较高，请谨慎确认交易信息",
                    "该卖家当前风险较高，请谨慎确认交易信息。"
            );
        }

        if (newAccount && highAmount) {
            return confirmDecision(
                    "HIGH_AMOUNT",
                    "本次交易金额较高，且当前账号仍处于新账号观察期，请确认交易信息后继续",
                    "本次交易金额较高，且当前账号仍处于新账号观察期，请确认交易信息后继续。"
            );
        }

        if (lowHistory && highAmount) {
            return confirmDecision(
                    "HIGH_AMOUNT",
                    "本次交易金额较高，且当前账号历史成交较少，请确认交易信息后继续",
                    "本次交易金额较高，且当前账号历史成交较少，请确认交易信息后继续。"
            );
        }

        if (newAccount && lowHistory) {
            return confirmDecision(
                    "LOW_HISTORY",
                    "当前账号仍处于观察期且历史成交较少，请确认交易信息后继续",
                    "当前账号仍处于观察期且历史成交较少，请确认交易信息后继续。"
            );
        }

        if (finalComplianceScore < REVIEW_THRESHOLD) {
            return confirmDecision(
                    "AI_REVIEW_REQUIRED",
                    "模型判断本次交易仍需进一步确认，请核对交易信息后继续",
                    "模型判断本次交易仍需进一步确认，请核对交易信息后继续。"
            );
        }

        if (highAmount && finalComplianceScore < PASS_THRESHOLD) {
            return confirmDecision(
                    "HIGH_AMOUNT",
                    "本次交易金额较高，请确认交易信息后继续",
                    "本次交易金额较高，请确认交易信息后继续。"
            );
        }

        return passDecision();
    }

    private boolean isNewAccount(RiskFeatureSnapshot snapshot) {
        return snapshot.getRegisterDays() < NEW_ACCOUNT_DAYS_THRESHOLD;
    }

    private boolean isLowHistory(RiskFeatureSnapshot snapshot) {
        return snapshot.getCompletedTradeCount() <= LOW_HISTORY_THRESHOLD;
    }

    private boolean isHighAmount(RiskFeatureSnapshot snapshot) {
        return snapshot.getTransactionAmount() > HIGH_AMOUNT_THRESHOLD;
    }

    private boolean isHighRiskSeller(RiskFeatureSnapshot snapshot) {
        return snapshot.getSellerCreditScore() < REVIEW_THRESHOLD;
    }

    private boolean hasHardBadSignal(RiskFeatureSnapshot snapshot) {
        return snapshot.getReportCount() >= 3.0f
                || snapshot.getPublicCreditScore() < REVIEW_THRESHOLD
                || (snapshot.getRegisterDays() < NEW_ACCOUNT_DAYS_THRESHOLD && snapshot.getTradeCount() > 15.0f);
    }

    private Decision blockDecision(String reasonCode, String reasonText, String message) {
        return new Decision(403, "BLOCK", reasonCode, reasonText, message);
    }

    private Decision confirmDecision(String reasonCode, String reasonText, String message) {
        return new Decision(409, "CONFIRM", reasonCode, reasonText, message);
    }

    private Decision passDecision() {
        return new Decision(200, "PASS", "PASS", "浜ゆ槗鏍￠獙閫氳繃", "浜ゆ槗鏍￠獙閫氳繃銆?");
    }

    private Decision degradedConfirmDecision(String requestId) {
        log.warn("Python risk service degraded, defaulting to CONFIRM. requestId={}", requestId);
        return confirmDecision(
                "MODEL_SERVICE_DEGRADED",
                "Python risk service unavailable, manual confirmation required",
                "Python risk service unavailable, manual confirmation required"
        );
    }

    private void recordFinalTransactionRiskEventSafely(Long userId,
                                                       Product product,
                                                       OrderInfo orderInfo,
                                                       Float transactionAmount,
                                                       VerificationResult verificationResult) {
        Long counterpartyUserId = product == null ? null : product.getUserId();
        Long orderId = orderInfo == null ? null : orderInfo.getId();
        Long currentProductId = product == null ? null : product.getId();
        try {
            creditTransactionRiskEventService.recordFinalEvent(
                    userId,
                    counterpartyUserId,
                    orderId,
                    currentProductId,
                    USER_ROLE_BUYER,
                    SCENE_CODE_TRANSACTION_CREATE_ORDER_FINAL,
                    transactionAmount,
                    verificationResult
            );
        } catch (Exception e) {
            log.error(
                    "Failed to trigger final transaction risk event persistence. userId={}, counterpartyUserId={}, productId={}, orderId={}, requestId={}, riskAction={}, onnxInputFeatureCount={}",
                    userId,
                    counterpartyUserId,
                    currentProductId,
                    orderId,
                    verificationResult == null ? null : verificationResult.getRequestId(),
                    verificationResult == null ? null : verificationResult.getRiskAction(),
                    verificationResult == null ? null : verificationResult.getOnnxInputFeatureCount(),
                    e
            );
        }
    }

    private CreditRecord buildRiskAuditRecord(Product product, Long buyerUserId, Float transactionAmount, VerificationResult result) {
        CreditRecord record = new CreditRecord();
        record.setUserId(buyerUserId);
        record.setChangeType(CHANGE_TYPE_RISK_AUDIT);
        record.setChangeValue(result.getFinalComplianceScore() - result.getPublicCreditScore());
        record.setBeforeScore(result.getPublicCreditScore());
        record.setAfterScore(result.getFinalComplianceScore());
        record.setRelatedId(product.getId());
        record.setRecordType(RECORD_TYPE_AI_VERIFY);
        record.setRiskLevel(result.getRiskLevel());
        record.setRiskFeatures(buildRiskFeaturesJson(product.getId(), transactionAmount, result));
        record.setRequestId(result.getRequestId());
        record.setRemark("AI transaction verify requestId=" + result.getRequestId() + ", reason=" + result.getDecisionReason());
        return record;
    }

    private String buildRiskFeaturesJson(Long productId, Float transactionAmount, VerificationResult result) {
        return new StringBuilder()
                .append('{')
                .append("\"registerDays\":").append(String.format(Locale.US, "%.2f", result.getRegisterDays())).append(',')
                .append("\"tradeCount\":").append(String.format(Locale.US, "%.2f", result.getTradeCount())).append(',')
                .append("\"reportCount\":").append(String.format(Locale.US, "%.2f", result.getReportCount())).append(',')
                .append("\"avgReplyHours\":").append(String.format(Locale.US, "%.2f", result.getAvgReplyHours())).append(',')
                .append("\"realNameVerified\":").append(result.isRealNameVerified()).append(',')
                .append("\"demoParticipant\":").append(result.isDemoParticipant()).append(',')
                .append("\"trainingSampleEligible\":").append(!result.isDemoParticipant()).append(',')
                .append("\"publicCreditScore\":").append(result.getPublicCreditScore()).append(',')
                .append("\"sellerCreditScore\":").append(result.getSellerCreditScore()).append(',')
                .append("\"transactionAmount\":").append(String.format(Locale.US, "%.2f", transactionAmount)).append(',')
                .append("\"productId\":").append(productId).append(',')
                .append("\"fraudProbability\":").append(String.format(Locale.US, "%.4f", result.getFraudProbability())).append(',')
                .append("\"aiRawScore\":").append(result.getAiRawScore()).append(',')
                .append("\"aiWeight\":").append(String.format(Locale.US, "%.4f", result.getAiWeight())).append(',')
                .append("\"mechanismCompensationDelta\":").append(String.format(Locale.US, "%.4f", result.getMechanismCompensationDelta())).append(',')
                .append("\"finalComplianceScore\":").append(result.getFinalComplianceScore()).append(',')
                .append("\"onnxInputFeatureCount\":").append(result.getOnnxInputFeatureCount()).append(',')
                .append("\"main\":\"").append(escapeJson(result.getMainRiskFeature())).append("\",")
                .append("\"sub\":\"").append(escapeJson(result.getSubRiskFeature())).append("\",")
                .append("\"modelInputTensor\":\"").append(escapeJson(result.getModelInputTensor())).append("\",")
                .append("\"modelFeatures\":\"").append(escapeJson(result.getModelFeatures())).append("\",")
                .append("\"compensatedFeatures\":\"").append(escapeJson(result.getCompensatedFeatures())).append("\"")
                .append('}')
                .toString();
    }

    private String detectMainRiskFeature(float reportCount,
                                         float registerDays,
                                         float avgReplyHours,
                                         int publicCreditScore,
                                         int sellerCreditScore,
                                         String decisionReason) {
        if ("HIGH_RISK_SELLER".equals(decisionReason) || sellerCreditScore < REVIEW_THRESHOLD) {
            return "LowSellerCredit";
        }
        if (reportCount >= 3.0f) {
            return "HighReport";
        }
        if (publicCreditScore < REVIEW_THRESHOLD) {
            return "LowStaticCredit";
        }
        if (registerDays < 7.0f) {
            return "NewUser";
        }
        if (avgReplyHours > 12.0f) {
            return "SlowReply";
        }
        return "ModelBlend";
    }

    private String detectSubRiskFeature(float completedTradeCount, float transactionAmount, float tradeCount, float aiWeight) {
        if (completedTradeCount > 0.0f && aiWeight <= 0.4f) {
            return "TrustedHistory";
        }
        if (transactionAmount > 500.0f) {
            return "HighAmount";
        }
        if (tradeCount > 15.0f) {
            return "HighActivity";
        }
        return "RecentSignals";
    }

    private String mapRiskLevel(int score) {
        if (score >= 80) {
            return "LOW";
        }
        if (score >= 60) {
            return "MEDIUM";
        }
        return "HIGH";
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static class Decision {
        private final int status;
        private final String action;
        private final String reasonCode;
        private final String reasonText;
        private final String message;

        private Decision(int status, String action, String reasonCode, String reasonText, String message) {
            this.status = status;
            this.action = action;
            this.reasonCode = reasonCode;
            this.reasonText = reasonText;
            this.message = message;
        }
    }
}
