package com.cargoco.service;

import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;

public interface OrderDemoLogisticsService {
    void createAfterPayment(OrderInfo order);

    OrderDemoLogistics getByOrderId(Long orderId);

    OrderDemoLogistics prepareForDetail(OrderInfo order);

    void assertReadyForReceipt(OrderInfo order);
}
