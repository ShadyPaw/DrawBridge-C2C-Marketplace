package com.cargoco.entity;

import lombok.Data;

import java.util.Date;

@Data
public class CreditRecord {
    private Long id;
    private Long userId;
    private Integer changeType;
    private Integer changeValue;
    private Integer beforeScore;
    private Integer afterScore;
    private Long relatedId;
    private Integer recordType;
    private String riskLevel;
    private String riskFeatures;
    private String requestId;
    private String remark;
    private Date createTime;
}