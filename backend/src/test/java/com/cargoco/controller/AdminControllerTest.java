package com.cargoco.controller;

import com.cargoco.common.PageResult;
import com.cargoco.entity.CreditTransactionRiskEvent;
import com.cargoco.entity.Notice;
import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.service.CategoryService;
import com.cargoco.service.CreditRecordService;
import com.cargoco.service.CreditTransactionRiskEventService;
import com.cargoco.service.DataInitService;
import com.cargoco.service.NoticeService;
import com.cargoco.service.OrderDemoLogisticsService;
import com.cargoco.service.OrderService;
import com.cargoco.service.ProductService;
import com.cargoco.service.ReportService;
import com.cargoco.service.RiskInferenceService;
import com.cargoco.service.PythonRiskClient;
import com.cargoco.service.UserService;
import com.cargoco.utils.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class AdminControllerTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private UserService userService;

    @MockBean
    private ProductService productService;

    @MockBean
    private OrderService orderService;

    @MockBean
    private ReportService reportService;

    @MockBean
    private NoticeService noticeService;

    @MockBean
    private CategoryService categoryService;

    @MockBean
    private RiskInferenceService riskInferenceService;

    @MockBean
    private PythonRiskClient pythonRiskClient;

    @MockBean
    private DataInitService dataInitService;

    @MockBean
    private CreditRecordService creditRecordService;

    @MockBean
    private OrderDemoLogisticsService orderDemoLogisticsService;

    @MockBean
    private CreditTransactionRiskEventService creditTransactionRiskEventService;

    private HttpHeaders createHeaders() {
        String token = jwtUtil.generateToken(1L, "admin", 1);
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + token);
        return headers;
    }

    @Test
    @DisplayName("admin order list should keep fulfillment fields available for the UI")
    public void orderListShouldExposeFulfillmentFields() {
        OrderInfo order = new OrderInfo();
        order.setId(10L);
        order.setOrderNo("ORD-ADMIN-001");
        order.setProductTitle("演示商品");
        order.setBuyerNickname("买家A");
        order.setSellerNickname("卖家B");
        order.setPrice(new BigDecimal("188.00"));
        order.setOrderStatus(2);
        order.setPayTime(new Date(1710000000000L));
        order.setShipTime(new Date(1710003600000L));
        order.setReceiveTime(new Date(1710007200000L));
        order.setReceiverName("张三");
        order.setReceiverPhone("13800000000");
        order.setFullAddress("广东省深圳市南山区科技园");

        PageResult<OrderInfo> pageResult = new PageResult<>(1L, Collections.singletonList(order), 1, 10);
        when(orderService.getAllOrders(isNull(), isNull(), eq(1), eq(10))).thenReturn(pageResult);

        HttpEntity<Void> entity = new HttpEntity<>(createHeaders());
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/order/list?pageNum=1&pageSize=10", HttpMethod.GET, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        List<Map<String, Object>> list = (List<Map<String, Object>>) data.get("list");
        Map<String, Object> first = list.get(0);
        assertEquals("张三", first.get("receiverName"));
        assertEquals("13800000000", first.get("receiverPhone"));
        assertEquals("广东省深圳市南山区科技园", first.get("fullAddress"));
        assertNotNull(first.get("payTime"));
        assertNotNull(first.get("shipTime"));
        assertNotNull(first.get("receiveTime"));
    }

    @Test
    @DisplayName("admin order detail should aggregate product status, logistics summary, and final risk summary")
    public void orderDetailShouldAggregateAllAdminFields() {
        OrderInfo order = new OrderInfo();
        order.setId(99L);
        order.setProductId(501L);
        order.setOrderNo("ORD-ADMIN-DETAIL");
        order.setProductTitle("已售商品");
        order.setBuyerNickname("买家A");
        order.setSellerNickname("卖家B");
        order.setPrice(new BigDecimal("256.00"));
        order.setOrderStatus(2);
        order.setShipTime(new Date(1710003600000L));
        order.setReceiverName("李四");
        order.setReceiverPhone("13900000000");
        order.setFullAddress("浙江省杭州市西湖区文三路");

        Product product = new Product();
        product.setId(501L);
        product.setProductStatus(3);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setOrderId(99L);
        logistics.setLogisticsStage(6);
        logistics.setCarrierName("Demo Express");
        logistics.setTrackingNo("HZ20260409001");
        logistics.setOriginCity("杭州");
        logistics.setDestinationCity("深圳");
        logistics.setLastAdvancedAt(new Date(1710010000000L));

        CreditTransactionRiskEvent event = new CreditTransactionRiskEvent();
        event.setOrderId(99L);
        event.setRequestId("req-admin-99");
        event.setRiskAction("PASS");
        event.setRiskReasonCode("PASS");
        event.setRiskReasonText("订单已创建，请及时完成支付");
        event.setFinalComplianceScore(92);
        event.setRiskLevel("LOW");

        when(orderService.getAdminDetail(99L)).thenReturn(order);
        when(productService.getById(501L)).thenReturn(product);
        when(orderDemoLogisticsService.getByOrderId(99L)).thenReturn(logistics);
        when(creditTransactionRiskEventService.findLatestByOrderId(99L)).thenReturn(event);

        HttpEntity<Void> entity = new HttpEntity<>(createHeaders());
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/order/detail/99", HttpMethod.GET, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        Map<String, Object> logisticsSummary = (Map<String, Object>) data.get("logisticsSummary");
        Map<String, Object> riskSummary = (Map<String, Object>) data.get("riskSummary");
        assertEquals(3, data.get("productStatus"));
        assertEquals(Boolean.TRUE, logisticsSummary.get("exists"));
        assertEquals(6, logisticsSummary.get("logisticsStage"));
        assertEquals("Demo Express", logisticsSummary.get("carrierName"));
        assertEquals("HZ20260409001", logisticsSummary.get("trackingNo"));
        assertEquals(Boolean.TRUE, riskSummary.get("hasFinalRiskEvent"));
        assertEquals("PASS", riskSummary.get("riskAction"));
        assertEquals("PASS", riskSummary.get("riskReasonCode"));
        assertEquals(92, riskSummary.get("finalComplianceScore"));
    }

    @Test
    @DisplayName("admin order detail should keep carrier and tracking hidden before shipment")
    public void orderDetailShouldHideCarrierAndTrackingBeforeShipment() {
        OrderInfo order = new OrderInfo();
        order.setId(100L);
        order.setProductId(601L);
        order.setOrderStatus(1);

        Product product = new Product();
        product.setId(601L);
        product.setProductStatus(3);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setOrderId(100L);
        logistics.setLogisticsStage(1);
        logistics.setCarrierName("Hidden Carrier");
        logistics.setTrackingNo("SHOULD-NOT-SHOW");

        when(orderService.getAdminDetail(100L)).thenReturn(order);
        when(productService.getById(601L)).thenReturn(product);
        when(orderDemoLogisticsService.getByOrderId(100L)).thenReturn(logistics);
        when(creditTransactionRiskEventService.findLatestByOrderId(100L)).thenReturn(null);

        HttpEntity<Void> entity = new HttpEntity<>(createHeaders());
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/order/detail/100", HttpMethod.GET, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        Map<String, Object> data = (Map<String, Object>) response.getBody().get("data");
        Map<String, Object> logisticsSummary = (Map<String, Object>) data.get("logisticsSummary");
        assertEquals(Boolean.TRUE, logisticsSummary.get("exists"));
        assertNull(logisticsSummary.get("carrierName"));
        assertNull(logisticsSummary.get("trackingNo"));
    }

    @Test
    @DisplayName("admin notice list should always load system notices only")
    public void noticeListShouldForceSystemType() {
        PageResult<Notice> pageResult = new PageResult<>(0L, Collections.emptyList(), 1, 10);
        when(noticeService.getAll(eq(1), eq(1), eq(10))).thenReturn(pageResult);

        HttpEntity<Void> entity = new HttpEntity<>(createHeaders());
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/notice/list?type=2&pageNum=1&pageSize=10", HttpMethod.GET, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(noticeService).getAll(1, 1, 10);
        verify(noticeService, never()).getAll(2, 1, 10);
    }

    @Test
    @DisplayName("admin notice add should always persist system notice type")
    public void noticeAddShouldForceSystemType() {
        Notice saved = new Notice();
        saved.setId(1L);
        saved.setType(1);
        saved.setTitle("公告");
        saved.setContent("内容");
        saved.setStatus(1);
        when(noticeService.add(any(Notice.class))).thenReturn(saved);

        HttpHeaders headers = createHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"title\":\"公告\",\"content\":\"内容\",\"type\":2,\"status\":1}", headers);
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/notice/add", HttpMethod.POST, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(noticeService).add(argThat(notice ->
                Integer.valueOf(1).equals(notice.getType())
                        && Long.valueOf(1L).equals(notice.getSenderId())
                        && "公告".equals(notice.getTitle())));
    }

    @Test
    @DisplayName("admin notice update should reject transaction notices")
    public void noticeUpdateShouldRejectTransactionNotice() {
        Notice existing = new Notice();
        existing.setId(8L);
        existing.setType(2);
        when(noticeService.getById(8L)).thenReturn(existing);

        HttpHeaders headers = createHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<String> entity = new HttpEntity<>("{\"id\":8,\"title\":\"更新\",\"content\":\"内容\",\"status\":1}", headers);
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/notice/update", HttpMethod.PUT, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(500, response.getBody().get("code"));
        assertEquals("交易通知不允许在公告管理中编辑", response.getBody().get("message"));
        verify(noticeService, never()).update(any(Notice.class));
    }

    @Test
    @DisplayName("admin notice delete should reject transaction notices")
    public void noticeDeleteShouldRejectTransactionNotice() {
        Notice existing = new Notice();
        existing.setId(9L);
        existing.setType(2);
        when(noticeService.getById(9L)).thenReturn(existing);

        HttpEntity<Void> entity = new HttpEntity<>(createHeaders());
        ResponseEntity<Map> response = restTemplate.exchange("/api/admin/notice/delete/9", HttpMethod.DELETE, entity, Map.class);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(500, response.getBody().get("code"));
        assertEquals("交易通知不允许在公告管理中删除", response.getBody().get("message"));
        verify(noticeService, never()).delete(9L);
    }
}
