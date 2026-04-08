package com.cargoco.service.impl;

import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.mapper.OrderInfoMapper;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.service.OrderDemoLogisticsService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderServiceImplTest {

    @Mock
    private OrderInfoMapper orderInfoMapper;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private OrderDemoLogisticsService orderDemoLogisticsService;

    @Mock
    private com.cargoco.service.TransactionNoticeService transactionNoticeService;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    @DisplayName("createOrder should reject duplicate active order for same buyer and product")
    public void shouldRejectCreateOrderWhenBuyerAlreadyHasActiveOrder() {
        OrderInfo creatingOrder = new OrderInfo();
        creatingOrder.setBuyerId(200L);
        creatingOrder.setProductId(300L);

        Product product = new Product();
        product.setId(300L);
        product.setUserId(500L);
        product.setProductStatus(1);

        OrderInfo existingOrder = new OrderInfo();
        existingOrder.setId(99L);
        existingOrder.setBuyerId(200L);
        existingOrder.setProductId(300L);
        existingOrder.setOrderStatus(0);

        when(productMapper.findById(300L)).thenReturn(product);
        when(orderInfoMapper.findLatestActiveByBuyerAndProduct(200L, 300L)).thenReturn(existingOrder);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> orderService.createOrder(creatingOrder));

        assertEquals("你已对该商品创建待处理订单，请前往订单详情继续处理", exception.getMessage());
        verify(orderInfoMapper, never()).insert(any(OrderInfo.class));
    }

    @Test
    @DisplayName("createOrder should create order when no active duplicate exists")
    public void shouldCreateOrderWhenNoActiveDuplicateExists() {
        OrderInfo creatingOrder = new OrderInfo();
        creatingOrder.setBuyerId(201L);
        creatingOrder.setProductId(301L);
        creatingOrder.setAddressId(401L);

        Product product = new Product();
        product.setId(301L);
        product.setUserId(501L);
        product.setProductStatus(1);
        product.setPrice(new java.math.BigDecimal("88.00"));
        product.setTradeMode(1);

        OrderInfo createdOrder = new OrderInfo();
        createdOrder.setId(123L);
        createdOrder.setBuyerId(201L);
        createdOrder.setProductId(301L);
        createdOrder.setOrderStatus(0);

        when(productMapper.findById(301L)).thenReturn(product);
        when(orderInfoMapper.findLatestActiveByBuyerAndProduct(201L, 301L)).thenReturn(null);
        when(orderInfoMapper.findDetailById(123L)).thenReturn(createdOrder);

        org.mockito.Mockito.doAnswer(invocation -> {
            OrderInfo order = invocation.getArgument(0);
            order.setId(123L);
            return 1;
        }).when(orderInfoMapper).insert(any(OrderInfo.class));

        OrderInfo result = orderService.createOrder(creatingOrder);

        assertEquals(123L, result.getId());
        verify(orderInfoMapper).insert(any(OrderInfo.class));
    }

    @Test
    @DisplayName("pay should mark order paid, mark product sold, and create demo logistics")
    public void shouldMarkOrderPaidAndCreateDemoLogisticsWhenPaySucceeds() {
        OrderInfo order = new OrderInfo();
        order.setId(10L);
        order.setBuyerId(200L);
        order.setProductId(300L);
        order.setOrderStatus(0);

        Product product = new Product();
        product.setId(300L);
        product.setProductStatus(1);

        when(orderInfoMapper.findById(10L)).thenReturn(order);
        when(productMapper.findById(300L)).thenReturn(product);

        orderService.pay(10L, 200L);

        ArgumentCaptor<OrderInfo> orderCaptor = ArgumentCaptor.forClass(OrderInfo.class);
        verify(orderInfoMapper).update(orderCaptor.capture());
        OrderInfo updatedOrder = orderCaptor.getValue();
        assertEquals(1, updatedOrder.getOrderStatus());
        assertNotNull(updatedOrder.getPayTime());
        verify(productMapper).updateStatus(300L, 3);
        verify(orderDemoLogisticsService).createAfterPayment(order);
        verify(transactionNoticeService).createOrderPaidNotifySeller(10L);
    }

    @Test
    @DisplayName("pay should reject non-buyer")
    public void shouldRejectPayWhenUserIsNotBuyer() {
        OrderInfo order = new OrderInfo();
        order.setId(11L);
        order.setBuyerId(201L);
        order.setProductId(301L);
        order.setOrderStatus(0);

        when(orderInfoMapper.findById(11L)).thenReturn(order);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> orderService.pay(11L, 999L));

        assertEquals("无权操作此订单", exception.getMessage());
        verify(orderInfoMapper, never()).update(any(OrderInfo.class));
        verify(productMapper, never()).findById(301L);
        verify(productMapper, never()).updateStatus(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyInt());
        verify(orderDemoLogisticsService, never()).createAfterPayment(any(OrderInfo.class));
        verify(transactionNoticeService, never()).createOrderPaidNotifySeller(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("pay should reject invalid order status")
    public void shouldRejectPayWhenOrderStatusIsInvalid() {
        OrderInfo order = new OrderInfo();
        order.setId(12L);
        order.setBuyerId(202L);
        order.setProductId(302L);
        order.setOrderStatus(1);

        when(orderInfoMapper.findById(12L)).thenReturn(order);

        RuntimeException exception = assertThrows(RuntimeException.class, () -> orderService.pay(12L, 202L));

        assertEquals("订单状态不正确", exception.getMessage());
        verify(orderInfoMapper, never()).update(any(OrderInfo.class));
        verify(productMapper, never()).findById(302L);
        verify(productMapper, never()).updateStatus(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyInt());
        verify(orderDemoLogisticsService, never()).createAfterPayment(any(OrderInfo.class));
        verify(transactionNoticeService, never()).createOrderPaidNotifySeller(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("ship should mark order shipped and notify buyer")
    public void shouldMarkOrderShippedAndNotifyBuyer() {
        OrderInfo order = new OrderInfo();
        order.setId(14L);
        order.setSellerId(204L);
        order.setOrderStatus(1);

        when(orderInfoMapper.findById(14L)).thenReturn(order);

        orderService.ship(14L, 204L);

        ArgumentCaptor<OrderInfo> orderCaptor = ArgumentCaptor.forClass(OrderInfo.class);
        verify(orderInfoMapper).update(orderCaptor.capture());
        OrderInfo updatedOrder = orderCaptor.getValue();
        assertEquals(2, updatedOrder.getOrderStatus());
        assertNotNull(updatedOrder.getShipTime());
        verify(transactionNoticeService).createOrderShippedNotifyBuyer(14L);
    }

    @Test
    @DisplayName("receive should complete order after delivery is confirmed")
    public void shouldCompleteOrderWhenReceiveSucceeds() {
        OrderInfo order = new OrderInfo();
        order.setId(13L);
        order.setBuyerId(203L);
        order.setProductId(303L);
        order.setOrderStatus(2);

        when(orderInfoMapper.findById(13L)).thenReturn(order);

        orderService.receive(13L, 203L);

        ArgumentCaptor<OrderInfo> orderCaptor = ArgumentCaptor.forClass(OrderInfo.class);
        verify(orderDemoLogisticsService).assertReadyForReceipt(order);
        verify(orderInfoMapper).update(orderCaptor.capture());
        OrderInfo updatedOrder = orderCaptor.getValue();
        assertEquals(3, updatedOrder.getOrderStatus());
        assertNotNull(updatedOrder.getReceiveTime());
        verify(productMapper).updateStatus(303L, 3);
        verify(transactionNoticeService).createOrderCompletedNotifyBuyer(13L);
        verify(transactionNoticeService).createOrderCompletedNotifySeller(13L);
    }
}
