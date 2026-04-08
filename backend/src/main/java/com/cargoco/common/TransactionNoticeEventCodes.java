package com.cargoco.common;

public final class TransactionNoticeEventCodes {

    private TransactionNoticeEventCodes() {
    }

    public static final String ORDER_PAID_NOTIFY_SELLER = "ORDER_PAID_NOTIFY_SELLER";
    public static final String ORDER_SHIPPED_NOTIFY_BUYER = "ORDER_SHIPPED_NOTIFY_BUYER";
    public static final String ORDER_DELIVERED_NOTIFY_BUYER = "ORDER_DELIVERED_NOTIFY_BUYER";
    public static final String ORDER_COMPLETED_NOTIFY_BUYER = "ORDER_COMPLETED_NOTIFY_BUYER";
    public static final String ORDER_COMPLETED_NOTIFY_SELLER = "ORDER_COMPLETED_NOTIFY_SELLER";
    public static final String BUYER_REFUND_APPLY_NOTIFY_SELLER = "BUYER_REFUND_APPLY_NOTIFY_SELLER";
    public static final String SELLER_REFUND_APPROVED_NOTIFY_BUYER = "SELLER_REFUND_APPROVED_NOTIFY_BUYER";
    public static final String SELLER_REFUND_REJECTED_NOTIFY_BUYER = "SELLER_REFUND_REJECTED_NOTIFY_BUYER";
}
