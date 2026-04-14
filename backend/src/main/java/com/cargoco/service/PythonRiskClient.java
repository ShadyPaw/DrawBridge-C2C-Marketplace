package com.cargoco.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Python 风控推理服务 HTTP 客户端
 * <p>
 * 职责：
 *   1. 将 RiskPredictRequest 序列化为 JSON，POST 到 Python 服务的 /risk/predict 接口
 *   2. 解析 Python 返回的 RiskPredictResponse
 *   3. 超时 / 异常 / 不可达时执行降级逻辑（默认返回 CONFIRM 级别概率）
 * <p>
 * 不引入 RestTemplate / WebClient 等额外依赖，使用 JDK 原生 HttpURLConnection
 * 保持最小改动面。
 */
@Service
public class PythonRiskClient {

    private static final Logger log = LoggerFactory.getLogger(PythonRiskClient.class);
    private static final float FALLBACK_FRAUD_PROBABILITY = 0.30f;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${risk.python-service.base-url:http://localhost:5000}")
    private String baseUrl;

    @Value("${risk.python-service.connect-timeout-ms:3000}")
    private int connectTimeoutMs;

    @Value("${risk.python-service.read-timeout-ms:5000}")
    private int readTimeoutMs;

    @PostConstruct
    public void init() {
        log.info("[PythonRiskClient] Configured: baseUrl={}, connectTimeout={}ms, readTimeout={}ms",
                baseUrl, connectTimeoutMs, readTimeoutMs);
        // 启动时尝试探活，仅记录日志，不阻塞启动
        try {
            boolean healthy = healthCheck();
            log.info("[PythonRiskClient] Python service health: {}", healthy ? "UP" : "DOWN (will fallback)");
        } catch (Exception e) {
            log.warn("[PythonRiskClient] Python service not available at startup (will fallback): {}", e.getMessage());
        }
    }

    /**
     * 调用 Python 服务进行风险推理。
     * 降级策略：Python 服务不可用 / 超时 / 返回异常时，返回降级结果（CONFIRM 区间概率）。
     */
    public RiskPredictResponse predict(RiskPredictRequest request) {
        try {
            String jsonBody = objectMapper.writeValueAsString(request);
            String responseBody = doPost(baseUrl + "/risk/predict", jsonBody);
            RiskPredictResponse response = objectMapper.readValue(responseBody, RiskPredictResponse.class);
            if (!response.isSuccess()) {
                log.warn("[PythonRiskClient] Python service returned failure: requestId={}, error={}",
                        request.getRequestId(), response.getErrorMessage());
            } else if (!response.isUsedModelInference()) {
                log.warn("[PythonRiskClient] Python service responded without model inference, requestId={}",
                        request.getRequestId());
            }
            return response;
        } catch (Exception e) {
            log.error("[PythonRiskClient] Failed to call Python risk service, falling back. requestId={}, error={}",
                    request.getRequestId(), e.getMessage());
            return buildFallbackResponse(request.getRequestId());
        }
    }

    /**
     * 健康检查
     */
    public boolean healthCheck() {
        try {
            URL url = new URL(baseUrl + "/health");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(connectTimeoutMs);
            conn.setReadTimeout(readTimeoutMs);
            int responseCode = conn.getResponseCode();
            conn.disconnect();
            return responseCode == 200;
        } catch (Exception e) {
            return false;
        }
    }

    private String doPost(String endpoint, String jsonBody) throws Exception {
        URL url = new URL(endpoint);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        conn.setDoOutput(true);
        conn.setConnectTimeout(connectTimeoutMs);
        conn.setReadTimeout(readTimeoutMs);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            os.flush();
        }

        int responseCode = conn.getResponseCode();
        java.io.InputStream is = responseCode >= 400
                ? conn.getErrorStream()
                : conn.getInputStream();

        byte[] data = org.springframework.util.StreamUtils.copyToByteArray(is);
        conn.disconnect();

        if (responseCode >= 400) {
            throw new RuntimeException("Python service HTTP " + responseCode + ": " + new String(data, StandardCharsets.UTF_8));
        }
        return new String(data, StandardCharsets.UTF_8);
    }

    /**
     * 降级：Python 服务不可用时，返回 CONFIRM 区间的默认概率
     * 不让系统崩溃，业务层会映射为 CONFIRM 动作
     */
    private RiskPredictResponse buildFallbackResponse(String requestId) {
        RiskPredictResponse response = new RiskPredictResponse();
        response.setRequestId(requestId != null ? requestId : "");
        response.setFraudProbability(FALLBACK_FRAUD_PROBABILITY);
        response.setModelVersion("fallback");
        response.setFeatureCount(0);
        response.setModelInputTensor("[]");
        response.setUsedModelInference(false);
        response.setSuccess(false);
        response.setErrorMessage("Python risk service unavailable, using fallback");
        return response;
    }
}
