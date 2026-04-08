package com.cargoco.entity;

import lombok.Data;

import java.util.Date;

@Data
public class OrderDemoLogistics {
    private Long id;
    private Long orderId;
    private String trackingNo;
    private String carrierName;
    private String originCity;
    private String destinationCity;
    private Integer logisticsStage;
    private Date nextVisibleAt;
    private Date lastAdvancedAt;
    private Date createTime;
    private Date updateTime;
}
