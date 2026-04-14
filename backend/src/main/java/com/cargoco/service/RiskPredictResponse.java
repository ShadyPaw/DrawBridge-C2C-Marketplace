package com.cargoco.service;

import lombok.Data;

/**
 * Python 风控推理响应 DTO
 * 与 Python 侧 schemas.RiskPredictResponse 字段对齐
 */
@Data
public class RiskPredictResponse {

    private String requestId;
    private float fraudProbability;
    private String modelVersion;
    private int featureCount;
    private String modelInputTensor;
    private boolean usedModelInference;
    private boolean success;
    private String errorMessage;
}
