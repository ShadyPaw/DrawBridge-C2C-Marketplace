package com.cargoco.service.impl;

import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.entity.UserAddress;
import com.cargoco.mapper.OrderDemoLogisticsMapper;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.mapper.UserAddressMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderDemoLogisticsServiceImplTest {

    @Mock
    private OrderDemoLogisticsMapper orderDemoLogisticsMapper;

    @Mock
    private ProductMapper productMapper;

    @Mock
    private UserAddressMapper userAddressMapper;

    @Mock
    private com.cargoco.service.TransactionNoticeService transactionNoticeService;

    @InjectMocks
    private OrderDemoLogisticsServiceImpl logisticsService;

    @Test
    @DisplayName("pay should create initial demo logistics record")
    public void shouldCreateInitialLogisticsRecordAfterPayment() {
        OrderInfo order = new OrderInfo();
        order.setId(21L);
        order.setProductId(301L);
        order.setAddressId(401L);
        order.setSellerId(11L);
        order.setBuyerId(12L);

        Product product = new Product();
        product.setId(301L);
        product.setLocation("深圳南山");

        UserAddress address = new UserAddress();
        address.setId(401L);
        address.setCity("厦门市");

        when(orderDemoLogisticsMapper.findByOrderId(21L)).thenReturn(null);
        when(productMapper.findById(301L)).thenReturn(product);
        when(userAddressMapper.findById(401L)).thenReturn(address);

        logisticsService.createAfterPayment(order);

        ArgumentCaptor<OrderDemoLogistics> captor = ArgumentCaptor.forClass(OrderDemoLogistics.class);
        verify(orderDemoLogisticsMapper).insert(captor.capture());
        OrderDemoLogistics created = captor.getValue();
        assertEquals(21L, created.getOrderId());
        assertEquals(0, created.getLogisticsStage());
        assertEquals("弗拉吉尔速运", created.getCarrierName());
        assertEquals("深圳", created.getOriginCity());
        assertEquals("厦门", created.getDestinationCity());
        assertTrue(created.getTrackingNo().startsWith("SZ"));
        assertNotNull(created.getLastAdvancedAt());
        assertNotNull(created.getNextVisibleAt());
        assertTrue(created.getNextVisibleAt().after(created.getLastAdvancedAt()));
    }

    @Test
    @DisplayName("before ship, logistics stage should stop at waiting pickup")
    public void shouldNotAdvanceBeyondWaitingPickupBeforeShip() {
        OrderInfo order = new OrderInfo();
        order.setId(22L);
        order.setOrderStatus(1);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setId(1L);
        logistics.setOrderId(22L);
        logistics.setLogisticsStage(1);
        logistics.setNextVisibleAt(new Date(System.currentTimeMillis() - 5000));

        when(orderDemoLogisticsMapper.findByOrderId(22L)).thenReturn(logistics);

        OrderDemoLogistics result = logisticsService.prepareForDetail(order);

        assertEquals(1, result.getLogisticsStage());
        verify(orderDemoLogisticsMapper, never()).update(logistics);
    }

    @Test
    @DisplayName("after seller ships, logistics stage can keep advancing")
    public void shouldAdvanceAfterSellerShips() {
        OrderInfo order = new OrderInfo();
        order.setId(23L);
        order.setOrderStatus(2);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setId(2L);
        logistics.setOrderId(23L);
        logistics.setLogisticsStage(1);
        logistics.setNextVisibleAt(new Date(System.currentTimeMillis() - 5000));

        when(orderDemoLogisticsMapper.findByOrderId(23L)).thenReturn(logistics);

        OrderDemoLogistics result = logisticsService.prepareForDetail(order);

        assertEquals(2, result.getLogisticsStage());
        assertNotNull(result.getLastAdvancedAt());
        assertNotNull(result.getNextVisibleAt());
        verify(orderDemoLogisticsMapper).update(logistics);
    }

    @Test
    @DisplayName("when logistics first reaches delivered stage, buyer transaction notice should be triggered")
    public void shouldTriggerDeliveredNoticeWhenStageReachesFinal() {
        OrderInfo order = new OrderInfo();
        order.setId(24L);
        order.setOrderStatus(2);

        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setId(3L);
        logistics.setOrderId(24L);
        logistics.setLogisticsStage(5);
        logistics.setNextVisibleAt(new Date(System.currentTimeMillis() - 5000));

        when(orderDemoLogisticsMapper.findByOrderId(24L)).thenReturn(logistics);

        OrderDemoLogistics result = logisticsService.prepareForDetail(order);

        assertEquals(6, result.getLogisticsStage());
        verify(orderDemoLogisticsMapper).update(logistics);
        verify(transactionNoticeService).createOrderDeliveredNotifyBuyer(24L, logistics);
    }
}
