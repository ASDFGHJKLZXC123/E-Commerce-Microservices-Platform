package com.ecommerce.common.events;

public final class Topics {
    private Topics() {}

    public static final String USER_EVENTS = "user-events";
    public static final String ORDER_EVENTS = "order-events";
    public static final String PAYMENT_EVENTS = "payment-events";
    public static final String INVENTORY_EVENTS = "inventory-events";
    public static final String NOTIFICATION_DLQ = "notification-dlq";
}
