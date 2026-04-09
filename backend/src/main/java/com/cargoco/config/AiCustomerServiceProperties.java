package com.cargoco.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Data
@Component
@ConfigurationProperties(prefix = "ai.customer-service")
public class AiCustomerServiceProperties {

    private String provider = "bailian";

    private String baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1";

    private String model = "qwen-plus";

    private Double temperature = 0.2d;

    private Integer connectTimeoutMs = 5000;

    private Integer readTimeoutMs = 15000;

    public String getApiKey() {
        return System.getenv("DASHSCOPE_API_KEY");
    }

    public boolean isConfigured() {
        return StringUtils.hasText(provider)
                && StringUtils.hasText(baseUrl)
                && StringUtils.hasText(model)
                && StringUtils.hasText(getApiKey());
    }
}
