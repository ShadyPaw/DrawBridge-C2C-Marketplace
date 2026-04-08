package com.cargoco.service.impl;

import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.mapper.OrderDemoLogisticsMapper;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserAddressMapper;
import com.cargoco.service.TransactionNoticeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderDemoLogisticsRefundGuardTest {

    @Mock
    private OrderDemoLogisticsMapper orderDemoLogisticsMapper;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private UserAddressMapper userAddressMapper;

    @Mock
    private TransactionNoticeService transactionNoticeService;

    @InjectMocks
    private OrderDemoLogisticsServiceImpl logisticsService;

    @Test
    @DisplayName("refunding order should stop logistics progression")
    void shouldStopAdvancingWhenOrderIsRefunding() {
        OrderInfo order = new OrderInfo();
        order.setId(7001L);
        order.setOrderStatus(5);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setId(1L);
        logistics.setOrderId(7001L);
        logistics.setLogisticsStage(1);
        logistics.setNextVisibleAt(new Date(System.currentTimeMillis() - 5000));

        when(orderDemoLogisticsMapper.findByOrderId(7001L)).thenReturn(logistics);

        OrderDemoLogistics result = logisticsService.prepareForDetail(order);

        assertEquals(1, result.getLogisticsStage());
        verify(orderDemoLogisticsMapper, never()).update(logistics);
        verify(transactionNoticeService, never()).createOrderDeliveredNotifyBuyer(7001L, logistics);
    }

    @Test
    @DisplayName("refunded order should also stop logistics progression")
    void shouldStopAdvancingWhenOrderIsRefunded() {
        OrderInfo order = new OrderInfo();
        order.setId(7002L);
        order.setOrderStatus(6);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setId(2L);
        logistics.setOrderId(7002L);
        logistics.setLogisticsStage(1);
        logistics.setNextVisibleAt(new Date(System.currentTimeMillis() - 5000));

        when(orderDemoLogisticsMapper.findByOrderId(7002L)).thenReturn(logistics);

        OrderDemoLogistics result = logisticsService.prepareForDetail(order);

        assertEquals(1, result.getLogisticsStage());
        verify(orderDemoLogisticsMapper, never()).update(logistics);
        verify(transactionNoticeService, never()).createOrderDeliveredNotifyBuyer(7002L, logistics);
    }
}
