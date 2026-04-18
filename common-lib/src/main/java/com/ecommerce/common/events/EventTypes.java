package com.ecommerce.common.events;

public final class EventTypes {
    private EventTypes() {}

    public static final String USER_REGISTERED = "UserRegistered";
    public static final String PASSWORD_RESET_REQUESTED = "PasswordResetRequested";

    public static final String ORDER_CREATED = "OrderCreated";
    public static final String ORDER_PAID = "OrderPaid";
    public static final String ORDER_CANCELLED = "OrderCancelled";
    public static final String ORDER_SHIPPED = "OrderShipped";
    public static final String ORDER_DELIVERED = "OrderDelivered";

    public static final String PAYMENT_INITIATED = "PaymentInitiated";
    public static final String PAYMENT_SUCCEEDED = "PaymentSucceeded";
    public static final String PAYMENT_FAILED = "PaymentFailed";
    public static final String PAYMENT_REFUNDED = "PaymentRefunded";

    public static final String STOCK_RESERVED = "StockReserved";
    public static final String STOCK_RELEASED = "StockReleased";
}
