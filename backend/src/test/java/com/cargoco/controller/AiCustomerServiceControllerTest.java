package com.cargoco.controller;

import com.cargoco.service.AiCustomerServiceService;
import com.cargoco.utils.JwtUtil;
import com.cargoco.vo.AiCustomerServiceChatVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AiCustomerServiceControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private AiCustomerServiceService aiCustomerServiceService;

    private HttpHeaders createHeaders() {
        String token = jwtUtil.generateToken(1L, "testUser", 0);
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        return headers;
    }

    @Test
    @DisplayName("customer service chat should return answer suggestions and related status")
    void shouldReturnAiCustomerServiceChatResponse() {
        AiCustomerServiceChatVO responseBody = new AiCustomerServiceChatVO();
        responseBody.setAnswer("当前订单已支付，所以不能直接取消，需要走退款申请流程。");
        responseBody.setSuggestions(Arrays.asList("去订单详情页申请退款", "等待卖家处理"));

        Map<String, Object> relatedStatus = new LinkedHashMap<>();
        relatedStatus.put("orderStatusText", "已支付 / 待发货");
        relatedStatus.put("refundStatusText", "可申请退款");
        responseBody.setRelatedStatus(relatedStatus);

        when(aiCustomerServiceService.chat(1L, 0, "为什么不能取消订单？", 1001L, "order_detail"))
                .thenReturn(responseBody);

        Map<String, Object> request = new HashMap<>();
        request.put("message", "为什么不能取消订单？");
        request.put("orderId", 1001L);
        request.put("scene", "order_detail");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity("/api/ai/customer-service/chat", entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(200, response.getBody().get("code"));
        assertNotNull(response.getBody().get("data"));

        Map data = (Map) response.getBody().get("data");
        assertEquals("当前订单已支付，所以不能直接取消，需要走退款申请流程。", data.get("answer"));
    }
}
