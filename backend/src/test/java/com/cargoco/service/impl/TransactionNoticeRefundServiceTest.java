package com.cargoco.service.impl;

import com.cargoco.common.TransactionNoticeEventCodes;
import com.cargoco.entity.Notice;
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

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionNoticeRefundServiceTest {

    @Mock
    private NoticeMapper noticeMapper;

    @Mock
    private OrderInfoMapper orderInfoMapper;

    @Mock
    private OrderDemoLogisticsMapper orderDemoLogisticsMapper;

    @InjectMocks
    private TransactionNoticeServiceImpl transactionNoticeService;

    @Test
    @DisplayName("refund apply should create seller transaction notice without logistics payload")
    void shouldCreateRefundAppliedNoticeForSeller() {
        OrderInfo order = buildRefundOrder();
        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(11L, TransactionNoticeEventCodes.BUYER_REFUND_APPLY_NOTIFY_SELLER, 1001L)).thenReturn(null);

        transactionNoticeService.createBuyerRefundApplyNotifySeller(1001L);

        ArgumentCaptor<Notice> captor = ArgumentCaptor.forClass(Notice.class);
        verify(noticeMapper).insert(captor.capture());
        Notice created = captor.getValue();
        assertEquals(TransactionNoticeEventCodes.BUYER_REFUND_APPLY_NOTIFY_SELLER, created.getEventCode());
        assertEquals(11L, created.getTargetUserId());
        assertTrue(created.getExtraJson().contains("\"refundReason\":\"地址填错了\""));
        assertTrue(created.getExtraJson().contains("\"actionPath\":\"/my/sold\""));
        assertFalse(created.getExtraJson().contains("trackingNo"));
    }

    @Test
    @DisplayName("refund approval should create buyer transaction notice without logistics payload")
    void shouldCreateRefundApprovedNoticeForBuyer() {
        OrderInfo order = buildRefundOrder();
        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(22L, TransactionNoticeEventCodes.SELLER_REFUND_APPROVED_NOTIFY_BUYER, 1001L)).thenReturn(null);

        transactionNoticeService.createSellerRefundApprovedNotifyBuyer(1001L);

        ArgumentCaptor<Notice> captor = ArgumentCaptor.forClass(Notice.class);
        verify(noticeMapper).insert(captor.capture());
        Notice created = captor.getValue();
        assertEquals(TransactionNoticeEventCodes.SELLER_REFUND_APPROVED_NOTIFY_BUYER, created.getEventCode());
        assertEquals(22L, created.getTargetUserId());
        assertTrue(created.getExtraJson().contains("\"refundFinishTime\""));
        assertFalse(created.getExtraJson().contains("trackingNo"));
    }

    @Test
    @DisplayName("refund rejection should create buyer transaction notice without logistics payload")
    void shouldCreateRefundRejectedNoticeForBuyer() {
        OrderInfo order = buildRefundOrder();
        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(22L, TransactionNoticeEventCodes.SELLER_REFUND_REJECTED_NOTIFY_BUYER, 1001L)).thenReturn(null);

        transactionNoticeService.createSellerRefundRejectedNotifyBuyer(1001L);

        ArgumentCaptor<Notice> captor = ArgumentCaptor.forClass(Notice.class);
        verify(noticeMapper).insert(captor.capture());
        Notice created = captor.getValue();
        assertEquals(TransactionNoticeEventCodes.SELLER_REFUND_REJECTED_NOTIFY_BUYER, created.getEventCode());
        assertEquals(22L, created.getTargetUserId());
        assertTrue(created.getExtraJson().contains("\"refundRejectReason\":\"请先确认订单信息\""));
        assertFalse(created.getExtraJson().contains("trackingNo"));
    }

    @Test
    @DisplayName("same order and same refund event should not create duplicate notice")
    void shouldNotCreateDuplicateRefundNotice() {
        OrderInfo order = buildRefundOrder();
        Notice existed = new Notice();
        existed.setId(9001L);

        when(orderInfoMapper.findDetailById(1001L)).thenReturn(order);
        when(noticeMapper.findTransactionNotice(22L, TransactionNoticeEventCodes.SELLER_REFUND_APPROVED_NOTIFY_BUYER, 1001L)).thenReturn(existed);

        transactionNoticeService.createSellerRefundApprovedNotifyBuyer(1001L);

        verify(noticeMapper, never()).insert(any(Notice.class));
    }

    private OrderInfo buildRefundOrder() {
        OrderInfo order = new OrderInfo();
        order.setId(1001L);
        order.setOrderNo("ORD1001");
        order.setSellerId(11L);
        order.setBuyerId(22L);
        order.setProductTitle("iPad 9 64G WiFi 平板电脑");
        order.setBuyerNickname("春日汽水");
        order.setSellerNickname("老周相机");
        order.setRefundReason("地址填错了");
        order.setRefundRejectReason("请先确认订单信息");
        order.setRefundApplyTime(new Date());
        order.setRefundFinishTime(new Date());
        return order;
    }
}
