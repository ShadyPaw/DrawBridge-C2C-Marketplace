package com.cargoco.service;

import com.cargoco.entity.OrderDemoLogistics;

public interface TransactionNoticeService {

    void createOrderPaidNotifySeller(Long orderId);

    void createOrderShippedNotifyBuyer(Long orderId);

    void createOrderDeliveredNotifyBuyer(Long orderId, OrderDemoLogistics logistics);

    void createOrderCompletedNotifyBuyer(Long orderId);

    void createOrderCompletedNotifySeller(Long orderId);

    void createBuyerRefundApplyNotifySeller(Long orderId);

    void createSellerRefundApprovedNotifyBuyer(Long orderId);

    void createSellerRefundRejectedNotifyBuyer(Long orderId);
}
