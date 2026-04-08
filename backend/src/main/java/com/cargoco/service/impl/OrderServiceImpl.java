package com.cargoco.service.impl;

import com.cargoco.common.PageResult;
import com.cargoco.entity.OrderInfo;
import com.cargoco.entity.Product;
import com.cargoco.mapper.OrderInfoMapper;
import com.cargoco.mapper.ProductMapper;
import com.cargoco.service.OrderDemoLogisticsService;
import com.cargoco.service.OrderService;
import com.cargoco.service.TransactionNoticeService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class OrderServiceImpl implements OrderService {

    @Autowired
    private OrderInfoMapper orderInfoMapper;

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private OrderDemoLogisticsService orderDemoLogisticsService;

    @Autowired
    private TransactionNoticeService transactionNoticeService;

    @Override
    @Transactional
    public OrderInfo createOrder(OrderInfo order) {
        Product product = productMapper.findById(order.getProductId());
        if (product == null) {
            throw new RuntimeException("商品不存在");
        }
        if (product.getProductStatus() != 1) {
            throw new RuntimeException("商品已下架或已售出");
        }
        if (product.getUserId().equals(order.getBuyerId())) {
            throw new RuntimeException("不能购买自己发布的商品");
        }

        OrderInfo existingActiveOrder = orderInfoMapper.findLatestActiveByBuyerAndProduct(order.getBuyerId(), order.getProductId());
        if (existingActiveOrder != null) {
            throw new RuntimeException("你已对该商品创建待处理订单，请前往订单详情继续处理");
        }

        String orderNo = "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        order.setOrderNo(orderNo);
        order.setSellerId(product.getUserId());
        order.setPrice(product.getPrice());
        order.setTradeMode(product.getTradeMode());
        order.setOrderStatus(0);
        orderInfoMapper.insert(order);
        return orderInfoMapper.findDetailById(order.getId());
    }

    @Override
    public OrderInfo getAdminDetail(Long id) {
        return orderInfoMapper.findDetailById(id);
    }

    @Override
    public OrderInfo getDetail(Long id) {
        OrderInfo detail = orderInfoMapper.findDetailById(id);
        if (detail != null) {
            detail.setDemoLogistics(orderDemoLogisticsService.prepareForDetail(detail));
        }
        return detail;
    }

    @Override
    @Transactional
    public void pay(Long id, Long buyerId) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getBuyerId().equals(buyerId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() != 0) {
            throw new RuntimeException("订单状态不正确");
        }

        Product product = productMapper.findById(order.getProductId());
        if (product == null) {
            throw new RuntimeException("商品不存在");
        }

        order.setOrderStatus(1);
        order.setPayTime(new Date());
        orderInfoMapper.update(order);
        productMapper.updateStatus(order.getProductId(), 3);
        orderDemoLogisticsService.createAfterPayment(order);
        transactionNoticeService.createOrderPaidNotifySeller(order.getId());
    }

    @Override
    @Transactional
    public void ship(Long id, Long sellerId) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() != 1) {
            throw new RuntimeException("订单状态不正确");
        }

        order.setOrderStatus(2);
        order.setShipTime(new Date());
        orderInfoMapper.update(order);
        transactionNoticeService.createOrderShippedNotifyBuyer(order.getId());
    }

    @Override
    @Transactional
    public void receive(Long id, Long buyerId) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getBuyerId().equals(buyerId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() != 2) {
            throw new RuntimeException("订单状态不正确");
        }

        orderDemoLogisticsService.assertReadyForReceipt(order);
        order.setOrderStatus(3);
        order.setReceiveTime(new Date());
        orderInfoMapper.update(order);
        productMapper.updateStatus(order.getProductId(), 3);
        transactionNoticeService.createOrderCompletedNotifyBuyer(order.getId());
        transactionNoticeService.createOrderCompletedNotifySeller(order.getId());
    }

    @Override
    @Transactional
    public void cancel(Long id, Long userId, String reason) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order != null && (order.getOrderStatus() == null || order.getOrderStatus() != 0)) {
            throw new RuntimeException("已支付订单请走申请退款流程");
        }
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getBuyerId().equals(userId) && !order.getSellerId().equals(userId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() >= 3) {
            throw new RuntimeException("订单已完成或已取消，无法取消");
        }

        order.setOrderStatus(4);
        order.setCancelTime(new Date());
        order.setCancelReason(reason);
        orderInfoMapper.update(order);
    }

    @Override
    @Transactional
    public void applyRefund(Long id, Long buyerId, String reason) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getBuyerId().equals(buyerId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() == null || order.getOrderStatus() != 1) {
            throw new RuntimeException("当前订单状态不支持申请退款");
        }
        if (!StringUtils.hasText(reason)) {
            throw new RuntimeException("请填写退款原因");
        }

        order.setOrderStatus(5);
        order.setRefundReason(reason.trim());
        order.setRefundApplyTime(new Date());
        order.setRefundRejectReason("");
        orderInfoMapper.update(order);
        transactionNoticeService.createBuyerRefundApplyNotifySeller(order.getId());
    }

    @Override
    @Transactional
    public void approveRefund(Long id, Long sellerId) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() == null || order.getOrderStatus() != 5) {
            throw new RuntimeException("当前订单不在退款处理中");
        }

        Product product = productMapper.findById(order.getProductId());
        if (product == null) {
            throw new RuntimeException("商品不存在");
        }

        order.setOrderStatus(6);
        order.setRefundFinishTime(new Date());
        orderInfoMapper.update(order);
        productMapper.updateStatus(order.getProductId(), 1);
        transactionNoticeService.createSellerRefundApprovedNotifyBuyer(order.getId());
    }

    @Override
    @Transactional
    public void rejectRefund(Long id, Long sellerId, String reason) {
        OrderInfo order = orderInfoMapper.findById(id);
        if (order == null) {
            throw new RuntimeException("订单不存在");
        }
        if (!order.getSellerId().equals(sellerId)) {
            throw new RuntimeException("无权操作此订单");
        }
        if (order.getOrderStatus() == null || order.getOrderStatus() != 5) {
            throw new RuntimeException("当前订单不在退款处理中");
        }

        order.setOrderStatus(1);
        order.setRefundRejectReason(StringUtils.hasText(reason) ? reason.trim() : "");
        orderInfoMapper.update(order);
        transactionNoticeService.createSellerRefundRejectedNotifyBuyer(order.getId());
    }

    @Override
    public PageResult<OrderInfo> getBuyerOrders(Long buyerId, Integer orderStatus, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<OrderInfo> list = orderInfoMapper.findByBuyerId(buyerId, orderStatus);
        PageInfo<OrderInfo> pageInfo = new PageInfo<>(list);
        return new PageResult<>(pageInfo.getTotal(), pageInfo.getList(), pageNum, pageSize);
    }

    @Override
    public PageResult<OrderInfo> getSellerOrders(Long sellerId, Integer orderStatus, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<OrderInfo> list = orderInfoMapper.findBySellerId(sellerId, orderStatus);
        PageInfo<OrderInfo> pageInfo = new PageInfo<>(list);
        return new PageResult<>(pageInfo.getTotal(), pageInfo.getList(), pageNum, pageSize);
    }

    @Override
    public PageResult<OrderInfo> getAllOrders(Integer orderStatus, String keyword, Integer pageNum, Integer pageSize) {
        PageHelper.startPage(pageNum, pageSize);
        List<OrderInfo> list = orderInfoMapper.findAll(orderStatus, keyword);
        PageInfo<OrderInfo> pageInfo = new PageInfo<>(list);
        return new PageResult<>(pageInfo.getTotal(), pageInfo.getList(), pageNum, pageSize);
    }

    @Override
    public Long countAll() {
        return orderInfoMapper.countAll();
    }

    @Override
    public Long countByStatus(Integer orderStatus) {
        return orderInfoMapper.countByStatus(orderStatus);
    }

    @Override
    @Transactional
    public void deleteOrder(Long id) {
        orderInfoMapper.deleteById(id);
    }
}
