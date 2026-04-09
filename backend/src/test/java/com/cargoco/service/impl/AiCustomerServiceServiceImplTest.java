package com.cargoco.service.impl;

import com.cargoco.entity.CreditTransactionRiskEvent;
import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.service.BailianCompatibleChatClient;
import com.cargoco.service.CreditTransactionRiskEventService;
import com.cargoco.service.OrderService;
import com.cargoco.vo.AiCustomerServiceChatVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiCustomerServiceServiceImplTest {

    @Mock
    private OrderService orderService;

    @Mock
    private CreditTransactionRiskEventService creditTransactionRiskEventService;

    @Mock
    private BailianCompatibleChatClient bailianCompatibleChatClient;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private AiCustomerServiceServiceImpl aiCustomerServiceService;

    @Test
    @DisplayName("chat should explain why paid order cannot be cancelled")
    void shouldExplainPaidOrderCannotBeCancelled() {
        OrderInfo order = new OrderInfo();
        order.setId(101L);
        order.setOrderNo("ORD-101");
        order.setBuyerId(1L);
        order.setSellerId(2L);
        order.setOrderStatus(1);

        when(orderService.getDetail(101L)).thenReturn(order);
        when(creditTransactionRiskEventService.findLatestByOrderId(101L)).thenReturn(null);
        when(bailianCompatibleChatClient.isConfigured()).thenReturn(false);

        AiCustomerServiceChatVO response = aiCustomerServiceService.chat(1L, 0, "为什么不能取消订单？", 101L, "order_detail");

        assertTrue(response.getAnswer().contains("不能再直接取消"));
        assertTrue(response.getAnswer().contains("退款申请流程"));
        assertEquals("已支付 / 待发货", response.getRelatedStatus().get("orderStatusText"));
        assertTrue(response.getSuggestions().contains("去订单详情页申请退款"));
        verify(orderService).getDetail(101L);
    }

    @Test
    @DisplayName("chat should explain risk result from real risk event")
    void shouldExplainRiskResultFromEvent() {
        OrderInfo order = new OrderInfo();
        order.setId(202L);
        order.setOrderNo("ORD-202");
        order.setBuyerId(1L);
        order.setSellerId(3L);
        order.setOrderStatus(0);

        CreditTransactionRiskEvent riskEvent = new CreditTransactionRiskEvent();
        riskEvent.setOrderId(202L);
        riskEvent.setRiskAction("BLOCK");
        riskEvent.setRiskReasonCode("REAL_NAME_REQUIRED");
        riskEvent.setRiskReasonText("请先完成实名认证后再继续交易");
        riskEvent.setFinalComplianceScore(40);
        riskEvent.setFeatureSnapshotJson("{\"registerDays\":1,\"tradeCount\":0}");

        when(orderService.getDetail(202L)).thenReturn(order);
        when(creditTransactionRiskEventService.findLatestByOrderId(202L)).thenReturn(riskEvent);
        when(bailianCompatibleChatClient.isConfigured()).thenReturn(false);

        AiCustomerServiceChatVO response = aiCustomerServiceService.chat(1L, 0, "为什么被风控拦截？", 202L, "risk");

        assertTrue(response.getAnswer().contains("BLOCK"));
        assertTrue(response.getAnswer().contains("请先完成实名认证后再继续交易"));
        assertEquals("BLOCK", response.getRelatedStatus().get("riskAction"));
        assertTrue(response.getSuggestions().contains("先完成实名认证"));
    }

    @Test
    @DisplayName("chat should reject inaccessible order context")
    void shouldRejectInaccessibleOrderContext() {
        OrderInfo order = new OrderInfo();
        order.setId(303L);
        order.setBuyerId(9L);
        order.setSellerId(10L);

        when(orderService.getDetail(303L)).thenReturn(order);

        SecurityException exception = assertThrows(SecurityException.class,
                () -> aiCustomerServiceService.chat(1L, 0, "订单状态是什么？", 303L, "order"));

        assertEquals("当前账号无权查看该订单的客服上下文", exception.getMessage());
    }

    @Test
    @DisplayName("chat should explain logistics visibility before shipment")
    void shouldExplainWhyFullLogisticsIsHiddenBeforeShipment() {
        OrderInfo order = new OrderInfo();
        order.setId(404L);
        order.setBuyerId(1L);
        order.setSellerId(2L);
        order.setOrderStatus(1);
        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setLogisticsStage(1);
        order.setDemoLogistics(logistics);

        when(orderService.getDetail(404L)).thenReturn(order);
        when(creditTransactionRiskEventService.findLatestByOrderId(404L)).thenReturn(null);
        when(bailianCompatibleChatClient.isConfigured()).thenReturn(false);

        AiCustomerServiceChatVO response = aiCustomerServiceService.chat(1L, 0, "为什么看不到完整物流？", 404L, "logistics");

        assertTrue(response.getAnswer().contains("卖家还没有发货"));
        assertTrue(response.getSuggestions().contains("联系卖家确认发货"));
        assertEquals("等待揽收", response.getRelatedStatus().get("logisticsStatusText"));
    }
}
