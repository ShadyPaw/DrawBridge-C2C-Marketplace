package com.cargoco.service.impl;

import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.mapper.OrderInfoMapper;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.service.OrderDemoLogisticsService;
import com.cargoco.service.TransactionNoticeService;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderRefundFlowServiceTest {

    @Mock
    private OrderInfoMapper orderInfoMapper;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private OrderDemoLogisticsService orderDemoLogisticsService;

    @Mock
    private TransactionNoticeService transactionNoticeService;

    @InjectMocks
    private OrderServiceImpl orderService;

    @Test
    @DisplayName("buyer can apply refund only when order is paid and unshipped")
    void shouldApplyRefundWhenOrderIsPaidAndUnshipped() {
        OrderInfo order = new OrderInfo();
        order.setId(201L);
        order.setBuyerId(301L);
        order.setOrderStatus(1);

        when(orderInfoMapper.findById(201L)).thenReturn(order);

        orderService.applyRefund(201L, 301L, "地址填错了");

        ArgumentCaptor<OrderInfo> captor = ArgumentCaptor.forClass(OrderInfo.class);
        verify(orderInfoMapper).update(captor.capture());
        OrderInfo updated = captor.getValue();
        assertEquals(5, updated.getOrderStatus());
        assertEquals("地址填错了", updated.getRefundReason());
        assertNotNull(updated.getRefundApplyTime());
        verify(transactionNoticeService).createBuyerRefundApplyNotifySeller(201L);
    }

    @Test
    @DisplayName("refund apply should fail for statuses other than waiting shipment")
    void shouldRejectRefundApplyForInvalidStatuses() {
        int[] invalidStatuses = {0, 2, 3, 4, 5, 6};
        for (int status : invalidStatuses) {
            long orderId = 300L + status;
            OrderInfo order = new OrderInfo();
            order.setId(orderId);
            order.setBuyerId(401L);
            order.setOrderStatus(status);

            when(orderInfoMapper.findById(orderId)).thenReturn(order);

            assertThrows(RuntimeException.class, () -> orderService.applyRefund(orderId, 401L, "不想买了"));
        }

        verify(orderInfoMapper, never()).update(any(OrderInfo.class));
        verify(transactionNoticeService, never()).createBuyerRefundApplyNotifySeller(anyLong());
    }

    @Test
    @DisplayName("paid order can no longer bypass refund flow through cancel")
    void shouldRejectCancelForPaidOrder() {
        OrderInfo order = new OrderInfo();
        order.setId(401L);
        order.setBuyerId(501L);
        order.setOrderStatus(1);

        when(orderInfoMapper.findById(401L)).thenReturn(order);

        assertThrows(RuntimeException.class, () -> orderService.cancel(401L, 501L, "不想买了"));

        verify(orderInfoMapper, never()).update(any(OrderInfo.class));
    }

    @Test
    @DisplayName("seller approving refund should finish refund and roll product back on sale")
    void shouldApproveRefundAndRollbackProduct() {
        OrderInfo order = new OrderInfo();
        order.setId(501L);
        order.setSellerId(601L);
        order.setProductId(701L);
        order.setOrderStatus(5);

        Product product = new Product();
        product.setId(701L);
        product.setProductStatus(3);

        when(orderInfoMapper.findById(501L)).thenReturn(order);
        when(productMapper.findById(701L)).thenReturn(product);

        orderService.approveRefund(501L, 601L);

        ArgumentCaptor<OrderInfo> captor = ArgumentCaptor.forClass(OrderInfo.class);
        verify(orderInfoMapper).update(captor.capture());
        OrderInfo updated = captor.getValue();
        assertEquals(6, updated.getOrderStatus());
        assertNotNull(updated.getRefundFinishTime());
        verify(productMapper).updateStatus(701L, 1);
        verify(transactionNoticeService).createSellerRefundApprovedNotifyBuyer(501L);
    }

    @Test
    @DisplayName("seller rejecting refund should move order back to waiting shipment and keep product sold")
    void shouldRejectRefundAndKeepProductSold() {
        OrderInfo order = new OrderInfo();
        order.setId(502L);
        order.setSellerId(602L);
        order.setProductId(702L);
        order.setOrderStatus(5);

        when(orderInfoMapper.findById(502L)).thenReturn(order);

        orderService.rejectRefund(502L, 602L, "请先确认订单信息");

        ArgumentCaptor<OrderInfo> captor = ArgumentCaptor.forClass(OrderInfo.class);
        verify(orderInfoMapper).update(captor.capture());
        OrderInfo updated = captor.getValue();
        assertEquals(1, updated.getOrderStatus());
        assertEquals("请先确认订单信息", updated.getRefundRejectReason());
        verify(productMapper, never()).updateStatus(702L, 1);
        verify(transactionNoticeService).createSellerRefundRejectedNotifyBuyer(502L);
    }

    @Test
    @DisplayName("only seller can approve or reject refund")
    void shouldRejectRefundHandlingWhenUserIsNotSeller() {
        OrderInfo order = new OrderInfo();
        order.setId(503L);
        order.setSellerId(603L);
        order.setProductId(703L);
        order.setOrderStatus(5);

        when(orderInfoMapper.findById(503L)).thenReturn(order);

        assertThrows(RuntimeException.class, () -> orderService.approveRefund(503L, 999L));
        assertThrows(RuntimeException.class, () -> orderService.rejectRefund(503L, 999L, "不同意"));

        verify(orderInfoMapper, never()).update(any(OrderInfo.class));
        verify(productMapper, never()).updateStatus(anyLong(), anyInt());
        verify(transactionNoticeService, never()).createSellerRefundApprovedNotifyBuyer(anyLong());
        verify(transactionNoticeService, never()).createSellerRefundRejectedNotifyBuyer(anyLong());
    }
}
