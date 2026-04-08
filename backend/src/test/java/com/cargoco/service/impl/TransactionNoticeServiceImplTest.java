package com.cargoco.service.impl;

import com.cargoco.common.TransactionNoticeEventCodes;
import com.cargoco.entity.Notice;
import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.mapper.NoticeMapper;
import com.cargoco.mapper.OrderDemoLogisticsMapper;
import com.cargoco.mapper.OrderInfoMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class TransactionNoticeServiceImplTest {

    @Mock
    private NoticeMapper noticeMapper;

    @Mock
    private OrderInfoMapper orderInfoMapper;

    @Mock
    private OrderDemoLogisticsMapper orderDemoLogisticsMapper;

    @InjectMocks
    private TransactionNoticeServiceImpl transactionNoticeService;

    @Test
    @DisplayName("pay success should create seller-side transaction notice once")
    public void shouldCreatePaidNoticeForSeller() {
        OrderInfo order = buildDetailOrder();

        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(11L, TransactionNoticeEventCodes.ORDER_PAID_NOTIFY_SELLER, 1001L)).thenReturn(null);

        transactionNoticeService.createOrderPaidNotifySeller(1001L);

        ArgumentCaptor<Notice> captor = ArgumentCaptor.forClass(Notice.class);
        verify(noticeMapper).insert(captor.capture());
        Notice created = captor.getValue();
        assertEquals(2, created.getType());
        assertEquals(TransactionNoticeEventCodes.ORDER_PAID_NOTIFY_SELLER, created.getEventCode());
        assertEquals(1001L, created.getBizId());
        assertEquals(11L, created.getTargetUserId());
        assertTrue(created.getContent().contains("请尽快安排发货"));
        assertTrue(created.getExtraJson().contains("\"actionPath\":\"/my/sold\""));
        assertTrue(!created.getExtraJson().contains("trackingNo"));
    }

    @Test
    @DisplayName("ship success should create buyer-side transaction notice with logistics info")
    public void shouldCreateShippedNoticeForBuyer() {
        OrderInfo order = buildDetailOrder();
        OrderDemoLogistics logistics = buildLogistics();

        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(orderDemoLogisticsMapper.findByOrderId(1001L)).thenReturn(logistics);
        when(noticeMapper.findTransactionNotice(22L, TransactionNoticeEventCodes.ORDER_SHIPPED_NOTIFY_BUYER, 1001L)).thenReturn(null);

        transactionNoticeService.createOrderShippedNotifyBuyer(1001L);

        ArgumentCaptor<Notice> captor = ArgumentCaptor.forClass(Notice.class);
        verify(noticeMapper).insert(captor.capture());
        Notice created = captor.getValue();
        assertEquals(22L, created.getTargetUserId());
        assertEquals(TransactionNoticeEventCodes.ORDER_SHIPPED_NOTIFY_BUYER, created.getEventCode());
        assertTrue(created.getContent().contains("运单号"));
        assertTrue(created.getExtraJson().contains("\"trackingNo\":\"GZ20260408224228031\""));
        assertTrue(created.getExtraJson().contains("\"carrierName\":\"艾派克快递\""));
    }

    @Test
    @DisplayName("receive success should create completion notices for buyer and seller")
    public void shouldCreateCompletedNoticesForBothSides() {
        OrderInfo order = buildDetailOrder();

        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(22L, TransactionNoticeEventCodes.ORDER_COMPLETED_NOTIFY_BUYER, 1001L)).thenReturn(null);
        when(noticeMapper.findTransactionNotice(11L, TransactionNoticeEventCodes.ORDER_COMPLETED_NOTIFY_SELLER, 1001L)).thenReturn(null);

        transactionNoticeService.createOrderCompletedNotifyBuyer(1001L);
        transactionNoticeService.createOrderCompletedNotifySeller(1001L);

        verify(noticeMapper).findTransactionNotice(22L, TransactionNoticeEventCodes.ORDER_COMPLETED_NOTIFY_BUYER, 1001L);
        verify(noticeMapper).findTransactionNotice(11L, TransactionNoticeEventCodes.ORDER_COMPLETED_NOTIFY_SELLER, 1001L);
        verify(noticeMapper, org.mockito.Mockito.times(2)).insert(any(Notice.class));
    }

    @Test
    @DisplayName("same order and same event should not create duplicate transaction notice")
    public void shouldNotCreateDuplicateNoticeForSameOrderEvent() {
        OrderInfo order = buildDetailOrder();
        Notice existed = new Notice();
        existed.setId(9001L);

        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(22L, TransactionNoticeEventCodes.ORDER_DELIVERED_NOTIFY_BUYER, 1001L)).thenReturn(existed);

        transactionNoticeService.createOrderDeliveredNotifyBuyer(1001L, buildLogistics());

        verify(noticeMapper, never()).insert(any(Notice.class));
    }

    private OrderInfo buildDetailOrder() {
        OrderInfo order = new OrderInfo();
        order.setId(1001L);
        order.setOrderNo("ORD1001");
        order.setSellerId(11L);
        order.setBuyerId(22L);
        order.setProductTitle("索尼降噪耳机");
        order.setBuyerNickname("海盐汽水");
        order.setSellerNickname("旧物仓");
        order.setReceiverName("李雷");
        order.setFullAddress("浙江省杭州市西湖区文三路 1 号");
        return order;
    }

    private OrderDemoLogistics buildLogistics() {
        OrderDemoLogistics logistics = new OrderDemoLogistics();
        logistics.setOrderId(1001L);
        logistics.setCarrierName("艾派克快递");
        logistics.setTrackingNo("GZ20260408224228031");
        logistics.setOriginCity("广州");
        logistics.setDestinationCity("杭州");
        logistics.setLogisticsStage(2);
        return logistics;
    }
}
