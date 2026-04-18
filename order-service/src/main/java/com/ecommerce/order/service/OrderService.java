package com.ecommerce.order.service;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.dto.PageResponse;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.common.events.Topics;
import com.ecommerce.common.exceptions.BusinessException;
import com.ecommerce.common.exceptions.ConflictException;
import com.ecommerce.common.exceptions.NotFoundException;
import com.ecommerce.common.util.IdGenerator;
import com.ecommerce.order.client.InventoryClient;
import com.ecommerce.order.client.ProductClient;
import com.ecommerce.order.domain.*;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.outbox.EventOutbox;
import com.ecommerce.order.outbox.EventOutboxRepository;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.repository.OrderStatusHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class OrderService {
    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orders;
    private final OrderStatusHistoryRepository history;
    private final EventOutboxRepository outbox;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;

    public OrderService(OrderRepository orders, OrderStatusHistoryRepository history,
                        EventOutboxRepository outbox, ProductClient productClient,
                        InventoryClient inventoryClient) {
        this.orders = orders;
        this.history = history;
        this.outbox = outbox;
        this.productClient = productClient;
        this.inventoryClient = inventoryClient;
    }

    @Transactional
    public OrderResponse create(UUID userId, String idempotencyKey, CreateOrderRequest req) {
        if (idempotencyKey != null) {
            var existing = orders.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
            if (existing.isPresent()) {
                log.info("Returning existing order for idempotency key {}", idempotencyKey);
                return OrderResponse.from(existing.get());
            }
        }

        // 1. Price lookup + variant/product resolution
        List<OrderItem> items = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        String currency = "USD";

        for (CreateOrderRequest.Item item : req.items()) {
            String sku = item.sku();
            ProductClient.ProductResponse product = productClient.getProductBySku(sku);
            BigDecimal unitPrice = product.basePrice();
            if (product.variants() != null) {
                for (var v : product.variants()) {
                    if (sku.equals(v.sku())) {
                        BigDecimal delta = v.priceDelta() == null ? BigDecimal.ZERO : v.priceDelta();
                        unitPrice = unitPrice.add(delta);
                        break;
                    }
                }
            }
            currency = product.currency();

            OrderItem oi = new OrderItem();
            oi.setSku(sku);
            oi.setProductId(product.id());
            oi.setName(product.name());
            oi.setQuantity(item.quantity());
            oi.setUnitPrice(unitPrice);
            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.quantity()));
            oi.setLineTotal(lineTotal);
            items.add(oi);
            subtotal = subtotal.add(lineTotal);
        }

        // 2. Reserve stock via Inventory service
        String orderId = IdGenerator.generate("order");
        var inventoryItems = req.items().stream()
                .map(i -> new InventoryClient.ReserveRequest.Item(i.sku(), i.quantity()))
                .toList();
        try {
            inventoryClient.reserve(new InventoryClient.ReserveRequest(orderId, inventoryItems, 900));
        } catch (Exception e) {
            log.warn("Stock reservation failed for order {}: {}", orderId, e.getMessage());
            throw new ConflictException("INSUFFICIENT_STOCK", "Unable to reserve stock: " + e.getMessage());
        }

        // 3. Persist order in the same tx as outbox insert
        BigDecimal tax = BigDecimal.ZERO;
        BigDecimal shipping = BigDecimal.ZERO;
        BigDecimal total = subtotal.add(tax).add(shipping);

        Order order = new Order();
        order.setId(orderId);
        order.setUserId(userId);
        order.setStatus(OrderStatus.PAYMENT_PENDING);
        order.setSubtotal(subtotal);
        order.setTax(tax);
        order.setShipping(shipping);
        order.setTotal(total);
        order.setCurrency(currency);
        order.setShippingAddress(req.shippingAddress() == null
                ? Map.of("id", req.shippingAddressId())
                : req.shippingAddress());
        order.setPaymentMethodId(req.paymentMethodId());
        order.setIdempotencyKey(idempotencyKey);
        order.setItems(items);
        order = orders.save(order);

        recordHistory(order.getId(), null, OrderStatus.PAYMENT_PENDING, "Order created", userId.toString());
        enqueueEvent(EventTypes.ORDER_CREATED, order);
        log.info("Created order {} for user {} total={}", order.getId(), userId, total);
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(UUID userId, String orderId, boolean adminView) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found"));
        if (!adminView && !order.getUserId().equals(userId)) {
            throw new NotFoundException("Order not found");
        }
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> listForUser(UUID userId, int page, int size) {
        Page<Order> result = orders.findByUserId(userId,
                PageRequest.of(Math.max(0, page), Math.min(size, 100),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return new PageResponse<>(result.getContent().stream().map(OrderResponse::from).toList(),
                result.hasNext() ? String.valueOf(page + 1) : null,
                result.hasNext(), result.getTotalElements());
    }

    @Transactional
    public OrderResponse cancel(UUID userId, String orderId) {
        Order order = orders.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Order not found"));
        if (!order.getUserId().equals(userId)) {
            throw new NotFoundException("Order not found");
        }
        if (!order.getStatus().canTransitionTo(OrderStatus.CANCELLED)) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Cannot cancel order in status " + order.getStatus());
        }
        OrderStatus prev = order.getStatus();
        order.setStatus(OrderStatus.CANCELLED);
        orders.save(order);
        recordHistory(orderId, prev, OrderStatus.CANCELLED, "Customer cancellation", userId.toString());
        enqueueEvent(EventTypes.ORDER_CANCELLED, order);
        return OrderResponse.from(order);
    }

    @Transactional
    public void markPaid(String orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order not found"));
        transition(order, OrderStatus.PAID, "Payment succeeded", "system");
        enqueueEvent(EventTypes.ORDER_PAID, order);
    }

    @Transactional
    public void markFailed(String orderId, String reason) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order not found"));
        transition(order, OrderStatus.FAILED, reason, "system");
        enqueueEvent(EventTypes.ORDER_CANCELLED, order);
    }

    @Transactional
    public OrderResponse markShipped(String orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order not found"));
        transition(order, OrderStatus.SHIPPED, "Shipped", "admin");
        enqueueEvent(EventTypes.ORDER_SHIPPED, order);
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse markDelivered(String orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order not found"));
        transition(order, OrderStatus.DELIVERED, "Delivered", "admin");
        enqueueEvent(EventTypes.ORDER_DELIVERED, order);
        return OrderResponse.from(order);
    }

    @Transactional
    public void markRefunded(String orderId) {
        Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order not found"));
        if (!order.getStatus().canTransitionTo(OrderStatus.REFUNDED)) return;
        transition(order, OrderStatus.REFUNDED, "Refund completed", "system");
    }

    private void transition(Order order, OrderStatus target, String reason, String by) {
        if (!order.getStatus().canTransitionTo(target)) {
            throw new BusinessException(HttpStatus.CONFLICT, "INVALID_TRANSITION",
                    "Cannot transition from " + order.getStatus() + " to " + target);
        }
        OrderStatus prev = order.getStatus();
        order.setStatus(target);
        orders.save(order);
        recordHistory(order.getId(), prev, target, reason, by);
    }

    private void recordHistory(String orderId, OrderStatus from, OrderStatus to, String reason, String by) {
        OrderStatusHistory h = new OrderStatusHistory();
        h.setOrderId(orderId);
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setReason(reason);
        h.setChangedBy(by);
        history.save(h);
    }

    private void enqueueEvent(String type, Order order) {
        EventOutbox row = new EventOutbox();
        row.setAggregateId(order.getId());
        row.setEventType(type);
        row.setTopic(Topics.ORDER_EVENTS);
        row.setCorrelationId(CorrelationContext.get());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("orderId", order.getId());
        payload.put("userId", order.getUserId().toString());
        payload.put("status", order.getStatus().name());
        payload.put("total", order.getTotal());
        payload.put("currency", order.getCurrency());
        payload.put("paymentMethodId", order.getPaymentMethodId());
        if (!order.getItems().isEmpty()) {
            payload.put("items", order.getItems().stream()
                    .map(i -> Map.<String, Object>of(
                            "sku", i.getSku(),
                            "quantity", i.getQuantity(),
                            "unitPrice", i.getUnitPrice()))
                    .toList());
        }
        row.setPayload(payload);
        outbox.save(row);
    }
}
