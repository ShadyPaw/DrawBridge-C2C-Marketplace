package com.cargoco.service.impl;

import com.cargoco.common.TransactionNoticeEventCodes;
import com.cargoco.entity.Notice;
import com.cargoco.entity.OrderDemoLogistics;
import com.cargoco.entity.OrderInfo;
import com.cargoco.mapper.NoticeMapper;
import com.cargoco.mapper.OrderDemoLogisticsMapper;
import com.cargoco.mapper.OrderInfoMapper;
import com.cargoco.service.TransactionNoticeService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class TransactionNoticeServiceImpl implements TransactionNoticeService {

    private static final long SYSTEM_SENDER_ID = 0L;
    private static final int TRANSACTION_NOTICE_TYPE = 2;
    @Autowired
    private NoticeMapper noticeMapper;

    @Autowired
    private OrderInfoMapper orderInfoMapper;

    @Autowired
    private OrderDemoLogisticsMapper orderDemoLogisticsMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public void createOrderPaidNotifySeller(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getSellerId() == null) {
            return;
        }

        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "立即发货");
        payload.put("actionPath", "/my/sold");
        payload.put("receiverName", order.getReceiverName());
        payload.put("fullAddress", order.getFullAddress());
        payload.put("payTime", formatTime(order.getPayTime()));

        createIfAbsent(
                order.getSellerId(),
                TransactionNoticeEventCodes.ORDER_PAID_NOTIFY_SELLER,
                order.getId(),
                "订单已支付，请尽快发货",
                buildPaidContent(order),
                payload
        );
    }

    @Override
    @Transactional
    public void createOrderShippedNotifyBuyer(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getBuyerId() == null) {
            return;
        }

        OrderDemoLogistics logistics = orderDemoLogisticsMapper.findByOrderId(orderId);
        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "查看订单");
        payload.put("actionPath", "/order/" + order.getId());
        payload.put("shipTime", formatTime(order.getShipTime()));
        payload.put("logistics", buildLogisticsPayload(logistics));

        createIfAbsent(
                order.getBuyerId(),
                TransactionNoticeEventCodes.ORDER_SHIPPED_NOTIFY_BUYER,
                order.getId(),
                "卖家已发货",
                buildShippedContent(order, logistics),
                payload
        );
    }

    @Override
    @Transactional
    public void createOrderDeliveredNotifyBuyer(Long orderId, OrderDemoLogistics logistics) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getBuyerId() == null) {
            return;
        }

        OrderDemoLogistics currentLogistics = logistics == null ? orderDemoLogisticsMapper.findByOrderId(orderId) : logistics;
        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "确认收货");
        payload.put("actionPath", "/order/" + order.getId());
        payload.put("logistics", buildLogisticsPayload(currentLogistics));

        createIfAbsent(
                order.getBuyerId(),
                TransactionNoticeEventCodes.ORDER_DELIVERED_NOTIFY_BUYER,
                order.getId(),
                "包裹已送达，等待确认收货",
                buildDeliveredContent(order),
                payload
        );
    }

    @Override
    @Transactional
    public void createOrderCompletedNotifyBuyer(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getBuyerId() == null) {
            return;
        }

        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "查看订单");
        payload.put("actionPath", "/order/" + order.getId());
        payload.put("receiveTime", formatTime(order.getReceiveTime()));

        createIfAbsent(
                order.getBuyerId(),
                TransactionNoticeEventCodes.ORDER_COMPLETED_NOTIFY_BUYER,
                order.getId(),
                "交易已完成",
                buildCompletedBuyerContent(order),
                payload
        );
    }

    @Override
    @Transactional
    public void createOrderCompletedNotifySeller(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getSellerId() == null) {
            return;
        }

        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "查看卖出订单");
        payload.put("actionPath", "/my/sold");
        payload.put("receiveTime", formatTime(order.getReceiveTime()));

        createIfAbsent(
                order.getSellerId(),
                TransactionNoticeEventCodes.ORDER_COMPLETED_NOTIFY_SELLER,
                order.getId(),
                "交易已完成",
                buildCompletedSellerContent(order),
                payload
        );
    }

    @Override
    @Transactional
    public void createBuyerRefundApplyNotifySeller(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getSellerId() == null) {
            return;
        }

        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "处理退款");
        payload.put("actionPath", "/my/sold");
        payload.put("refundReason", order.getRefundReason());
        payload.put("refundApplyTime", formatTime(order.getRefundApplyTime()));

        createIfAbsent(
                order.getSellerId(),
                TransactionNoticeEventCodes.BUYER_REFUND_APPLY_NOTIFY_SELLER,
                order.getId(),
                "买家已申请退款",
                buildRefundAppliedContent(order),
                payload
        );
    }

    @Override
    @Transactional
    public void createSellerRefundApprovedNotifyBuyer(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getBuyerId() == null) {
            return;
        }

        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "查看订单");
        payload.put("actionPath", "/order/" + order.getId());
        payload.put("refundReason", order.getRefundReason());
        payload.put("refundFinishTime", formatTime(order.getRefundFinishTime()));

        createIfAbsent(
                order.getBuyerId(),
                TransactionNoticeEventCodes.SELLER_REFUND_APPROVED_NOTIFY_BUYER,
                order.getId(),
                "卖家已同意退款",
                buildRefundApprovedContent(order),
                payload
        );
    }

    @Override
    @Transactional
    public void createSellerRefundRejectedNotifyBuyer(Long orderId) {
        OrderInfo order = loadDetail(orderId);
        if (order == null || order.getBuyerId() == null) {
            return;
        }

        Map<String, Object> payload = buildBasePayload(order);
        payload.put("actionLabel", "查看订单");
        payload.put("actionPath", "/order/" + order.getId());
        payload.put("refundReason", order.getRefundReason());
        payload.put("refundRejectReason", order.getRefundRejectReason());

        createIfAbsent(
                order.getBuyerId(),
                TransactionNoticeEventCodes.SELLER_REFUND_REJECTED_NOTIFY_BUYER,
                order.getId(),
                "卖家已拒绝退款",
                buildRefundRejectedContent(order),
                payload
        );
    }

    private void createIfAbsent(Long targetUserId,
                                String eventCode,
                                Long orderId,
                                String title,
                                String content,
                                Map<String, Object> payload) {
        if (targetUserId == null || orderId == null) {
            return;
        }
        Notice existed = noticeMapper.findTransactionNotice(targetUserId, eventCode, orderId);
        if (existed != null) {
            return;
        }

        Notice notice = new Notice();
        notice.setType(TRANSACTION_NOTICE_TYPE);
        notice.setEventCode(eventCode);
        notice.setBizId(orderId);
        notice.setTargetUserId(targetUserId);
        notice.setSenderId(SYSTEM_SENDER_ID);
        notice.setStatus(1);
        notice.setIsRead(0);
        notice.setTitle(title);
        notice.setContent(content);
        notice.setExtraJson(writePayload(payload));
        noticeMapper.insert(notice);
    }

    private OrderInfo loadDetail(Long orderId) {
        return orderId == null ? null : orderInfoMapper.findDetailById(orderId);
    }

    private Map<String, Object> buildBasePayload(OrderInfo order) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.getId());
        payload.put("orderNo", order.getOrderNo());
        payload.put("productTitle", order.getProductTitle());
        payload.put("productCover", order.getProductCover());
        payload.put("buyerNickname", order.getBuyerNickname());
        payload.put("sellerNickname", order.getSellerNickname());
        return payload;
    }

    private Map<String, Object> buildLogisticsPayload(OrderDemoLogistics logistics) {
        if (logistics == null) {
            return null;
        }
        Map<String, Object> logisticsPayload = new LinkedHashMap<>();
        logisticsPayload.put("carrierName", logistics.getCarrierName());
        logisticsPayload.put("trackingNo", logistics.getTrackingNo());
        logisticsPayload.put("originCity", logistics.getOriginCity());
        logisticsPayload.put("destinationCity", logistics.getDestinationCity());
        logisticsPayload.put("logisticsStage", logistics.getLogisticsStage());
        return logisticsPayload;
    }

    private String buildPaidContent(OrderInfo order) {
        String buyer = StringUtils.hasText(order.getBuyerNickname()) ? order.getBuyerNickname() : "买家";
        String title = safeProductTitle(order);
        return String.format("《%s》订单已完成支付，%s 已提交收货信息，请尽快安排发货。", title, buyer);
    }

    private String buildShippedContent(OrderInfo order, OrderDemoLogistics logistics) {
        String title = safeProductTitle(order);
        if (logistics == null) {
            return String.format("《%s》已发货，请留意订单详情中的物流进度。", title);
        }
        return String.format("《%s》已发货，当前物流为 %s，运单号 %s。", title, logistics.getCarrierName(), logistics.getTrackingNo());
    }

    private String buildDeliveredContent(OrderInfo order) {
        return String.format("《%s》已送达，请确认商品无误后完成本次交易。", safeProductTitle(order));
    }

    private String buildCompletedBuyerContent(OrderInfo order) {
        return String.format("《%s》交易已完成，感谢你的信任与配合。", safeProductTitle(order));
    }

    private String buildCompletedSellerContent(OrderInfo order) {
        String buyer = StringUtils.hasText(order.getBuyerNickname()) ? order.getBuyerNickname() : "买家";
        return String.format("《%s》已由 %s 确认收货，本次交易已完成。", safeProductTitle(order), buyer);
    }

    private String buildRefundAppliedContent(OrderInfo order) {
        String buyer = StringUtils.hasText(order.getBuyerNickname()) ? order.getBuyerNickname() : "买家";
        return String.format("《%s》订单已由 %s 提交退款申请，请尽快处理。", safeProductTitle(order), buyer);
    }

    private String buildRefundApprovedContent(OrderInfo order) {
        return String.format("《%s》退款申请已通过，本次交易已关闭。", safeProductTitle(order));
    }

    private String buildRefundRejectedContent(OrderInfo order) {
        if (StringUtils.hasText(order.getRefundRejectReason())) {
            return String.format("《%s》退款申请未通过，原因：%s", safeProductTitle(order), order.getRefundRejectReason());
        }
        return String.format("《%s》退款申请未通过，请查看订单详情。", safeProductTitle(order));
    }

    private String safeProductTitle(OrderInfo order) {
        if (order == null || !StringUtils.hasText(order.getProductTitle())) {
            return "该商品";
        }
        return order.getProductTitle();
    }

    private String formatTime(java.util.Date date) {
        return date == null ? null : new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").format(date);
    }

    private String writePayload(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize transaction notice payload", e);
        }
    }
}
