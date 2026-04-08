package com.cargoco.entity;

import lombok.Data;

import java.util.Date;

@Data
public class CreditTransactionRiskEvent {
    private Long id;
    private Long userId;
    private Long counterpartyUserId;
    private Long orderId;
    private Long productId;
    private String userRole;
    private String sceneCode;
    private Integer finalComplianceScore;
    private String riskAction;
    private String riskReasonCode;
    private String riskReasonText;
    private Float fraudProbability;
    private Integer aiRawScore;
    private Float aiWeight;
    private Boolean usedModelInference;
    private String requestId;
    private String riskLevel;
    private String featureSnapshotJson;
    private Date createTime;
}
