package com.cargoco.service;

import com.cargoco.config.AiCustomerServiceProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class BailianCompatibleChatClient {

    private final AiCustomerServiceProperties properties;
    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    public BailianCompatibleChatClient(AiCustomerServiceProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeoutMs());
        requestFactory.setReadTimeout(properties.getReadTimeoutMs());
        this.restTemplate = new RestTemplate(requestFactory);
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    public String chat(String systemPrompt, String userPrompt) {
        if (!"bailian".equalsIgnoreCase(properties.getProvider())) {
            throw new IllegalStateException("当前 AI 客服提供商不是 bailian");
        }
        if (!properties.isConfigured()) {
            throw new IllegalStateException("未检测到 DASHSCOPE_API_KEY，无法调用百炼云端 API");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(properties.getApiKey());

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", properties.getModel());
        requestBody.put("temperature", properties.getTemperature());
        requestBody.put("messages", Arrays.asList(
                buildMessage("system", systemPrompt),
                buildMessage("user", userPrompt)
        ));

        ResponseEntity<String> response = restTemplate.postForEntity(
                normalizeBaseUrl(properties.getBaseUrl()) + "/chat/completions",
                new HttpEntity<>(requestBody, headers),
                String.class
        );
        return extractMessageContent(response.getBody());
    }

    private Map<String, String> buildMessage(String role, String content) {
        Map<String, String> message = new LinkedHashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private String normalizeBaseUrl(String baseUrl) {
        if (!StringUtils.hasText(baseUrl)) {
            return "";
        }
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private String extractMessageContent(String rawBody) {
        if (!StringUtils.hasText(rawBody)) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isTextual()) {
                return contentNode.asText();
            }
            if (contentNode.isArray()) {
                List<String> parts = new ArrayList<>();
                for (JsonNode item : contentNode) {
                    if (item.isTextual()) {
                        parts.add(item.asText());
                        continue;
                    }
                    JsonNode textNode = item.path("text");
                    if (textNode.isTextual()) {
                        parts.add(textNode.asText());
                    }
                }
                return String.join("", parts);
            }
            return contentNode.toString();
        } catch (IOException e) {
            throw new IllegalStateException("解析百炼返回结果失败", e);
        }
    }
}
