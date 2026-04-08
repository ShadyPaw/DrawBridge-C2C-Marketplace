package com.cargoco.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

@Data
public class AdminOrderDetailVO {
    private Long id;
    private String orderNo;
    private Long productId;
    private String productTitle;
    private String productCover;
    private Long buyerId;
    private Long sellerId;
    private String buyerNickname;
    private String sellerNickname;
    private BigDecimal price;
    private Integer orderStatus;
    private Integer productStatus;
    private Date createTime;
    private Date payTime;
    private Date shipTime;
    private Date receiveTime;
    private String receiverName;
    private String receiverPhone;
    private String fullAddress;
    private String refundReason;
    private Date refundApplyTime;
    private Date refundFinishTime;
    private String refundRejectReason;
    private String remark;
    private LogisticsSummary logisticsSummary;
    private RiskSummary riskSummary;

    @Data
    public static class LogisticsSummary {
        private boolean exists;
        private Integer logisticsStage;
        private String logisticsStatusText;
        private String carrierName;
        private String trackingNo;
        private String originCity;
        private String destinationCity;
        private Date lastAdvancedAt;
        private Date createTime;
    }

    @Data
    public static class RiskSummary {
        private boolean hasFinalRiskEvent;
        private String requestId;
        private String riskAction;
        private String riskReasonCode;
        private String riskReasonText;
        private Integer finalComplianceScore;
        private String riskLevel;
        private Date createTime;
    }
}
