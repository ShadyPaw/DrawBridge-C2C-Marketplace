package com.cargoco.controller;

import com.cargoco.entity.UserFeedback;
import com.cargoco.service.UserFeedbackService;
import com.cargoco.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FeedbackControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    @LocalServerPort
    private int port;

    @MockBean
    private UserFeedbackService userFeedbackService;

    private HttpHeaders createHeaders() {
        String token = jwtUtil.generateToken(1L, "testUser", 0);
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        return headers;
    }

    @Test
    @DisplayName("feedback submit should require login")
    void shouldRequireLoginForFeedbackSubmit() {
        Map<String, Object> request = new HashMap<>();
        request.put("feedbackType", 1);
        request.put("content", "页面出现空白，刷新后才恢复正常。");

        TestRestTemplate unauthenticatedTemplate = new TestRestTemplate();
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setOutputStreaming(false);
        unauthenticatedTemplate.getRestTemplate().setRequestFactory(requestFactory);

        ResponseEntity<Map> response = unauthenticatedTemplate.postForEntity(
                "http://localhost:" + port + "/api/feedback/create",
                request,
                Map.class
        );

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
    }

    @Test
    @DisplayName("feedback submit should validate required fields")
    void shouldValidateFeedbackRequest() {
        Map<String, Object> request = new HashMap<>();
        request.put("feedbackType", 2);
        request.put("content", "太短");

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity("/api/feedback/create", entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(500, response.getBody().get("code"));
        assertEquals("反馈内容长度需控制在10到300字之间", response.getBody().get("message"));
    }

    @Test
    @DisplayName("feedback submit should use logged in user identity and keep image urls")
    void shouldCreateFeedbackUsingLoggedInUserIdentity() {
        UserFeedback saved = new UserFeedback();
        saved.setId(6001L);
        saved.setStatus(0);

        when(userFeedbackService.create(any(UserFeedback.class))).thenReturn(saved);

        Map<String, Object> request = new HashMap<>();
        request.put("feedbackType", 2);
        request.put("content", "订单页支付后回到首页时，按钮状态刷新得有点慢，建议再优化一下。");
        request.put("contact", "demo@example.com");
        request.put("pagePath", "/order/6001");
        request.put("imageUrls", Arrays.asList("/uploads/feedback/a.png", "/uploads/feedback/b.png"));

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(request, createHeaders());
        ResponseEntity<Map> response = restTemplate.postForEntity("/api/feedback/create", entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(200, response.getBody().get("code"));
        assertNotNull(response.getBody().get("data"));

        ArgumentCaptor<UserFeedback> captor = ArgumentCaptor.forClass(UserFeedback.class);
        verify(userFeedbackService).create(captor.capture());
        UserFeedback submitted = captor.getValue();
        assertEquals(Long.valueOf(1L), submitted.getUserId());
        assertEquals("testUser", submitted.getUsername());
        assertEquals(Integer.valueOf(2), submitted.getFeedbackType());
        assertEquals("/order/6001", submitted.getPagePath());
        assertEquals(2, submitted.getImageUrlList().size());
    }
}
