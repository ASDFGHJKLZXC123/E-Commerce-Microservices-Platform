package com.ecommerce.inventory.service;

import com.ecommerce.common.correlation.CorrelationContext;
import com.ecommerce.common.events.EventEnvelope;
import com.ecommerce.common.events.EventTypes;
import com.ecommerce.common.events.Topics;
import com.ecommerce.common.exceptions.NotFoundException;
import com.ecommerce.inventory.domain.Inventory;
import com.ecommerce.inventory.domain.StockMovement;
import com.ecommerce.inventory.domain.StockReservation;
import com.ecommerce.inventory.dto.*;
import com.ecommerce.inventory.repository.InventoryRepository;
import com.ecommerce.inventory.repository.StockMovementRepository;
import com.ecommerce.inventory.repository.StockReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class InventoryService {
    private static final Logger log = LoggerFactory.getLogger(InventoryService.class);

    private final InventoryRepository inventory;
    private final StockReservationRepository reservations;
    private final StockMovementRepository movements;
    private final KafkaTemplate<String, Object> kafka;

    public InventoryService(InventoryRepository inventory,
                            StockReservationRepository reservations,
                            StockMovementRepository movements,
                            KafkaTemplate<String, Object> kafka) {
        this.inventory = inventory;
        this.reservations = reservations;
        this.movements = movements;
        this.kafka = kafka;
    }

    @Transactional(readOnly = true)
    public InventoryDto getBySku(String sku) {
        Inventory i = inventory.findById(sku)
                .orElseThrow(() -> new NotFoundException("SKU not found: " + sku));
        return InventoryDto.from(i);
    }

    /**
     * Reserve stock for an order. Uses pessimistic row locks to prevent oversell.
     * If any item is unavailable, rolls back and throws InsufficientStockException.
     */
    @Transactional
    public ReserveResponse reserve(ReserveRequest req) {
        int ttlSeconds = req.reservationTtlSeconds() > 0 ? req.reservationTtlSeconds() : 900;
        Instant expiresAt = Instant.now().plus(Duration.ofSeconds(ttlSeconds));

        List<StockReservation> created = new ArrayList<>();
        List<InsufficientStockException.Unavailable> unavailable = new ArrayList<>();

        for (ReserveRequest.Item item : req.items()) {
            Inventory inv = inventory.findByIdForUpdate(item.sku())
                    .orElseThrow(() -> new NotFoundException("SKU not found: " + item.sku()));

            if (inv.getAvailableQty() < item.quantity()) {
                unavailable.add(new InsufficientStockException.Unavailable(
                        item.sku(), item.quantity(), inv.getAvailableQty()));
                continue;
            }

            inv.setAvailableQty(inv.getAvailableQty() - item.quantity());
            inv.setReservedQty(inv.getReservedQty() + item.quantity());
            inventory.save(inv);

            StockReservation r = new StockReservation();
            r.setOrderId(req.orderId());
            r.setSku(item.sku());
            r.setQuantity(item.quantity());
            r.setStatus(StockReservation.Status.RESERVED);
            r.setExpiresAt(expiresAt);
            created.add(reservations.save(r));
        }

        if (!unavailable.isEmpty()) {
            throw new InsufficientStockException(unavailable);
        }

        publishEvent(EventTypes.STOCK_RESERVED, req.orderId(),
                Map.of("orderId", req.orderId(), "items", req.items(),
                        "expiresAt", expiresAt.toString()));
        log.info("Reserved {} items for order {}", created.size(), req.orderId());

        return new ReserveResponse(created.get(0).getId().toString(),
                req.orderId(), "RESERVED", expiresAt);
    }

    /**
     * Release reservation for an order (e.g., payment failed / order cancelled).
     */
    @Transactional
    public void release(String orderId) {
        List<StockReservation> items = reservations.findByOrderId(orderId);
        for (StockReservation r : items) {
            if (r.getStatus() == StockReservation.Status.RESERVED) {
                Inventory inv = inventory.findByIdForUpdate(r.getSku())
                        .orElseThrow(() -> new NotFoundException("SKU not found: " + r.getSku()));
                inv.setAvailableQty(inv.getAvailableQty() + r.getQuantity());
                inv.setReservedQty(Math.max(0, inv.getReservedQty() - r.getQuantity()));
                inventory.save(inv);

                r.setStatus(StockReservation.Status.RELEASED);
                reservations.save(r);
            }
        }
        publishEvent(EventTypes.STOCK_RELEASED, orderId, Map.of("orderId", orderId));
        log.info("Released reservations for order {}", orderId);
    }

    /**
     * Confirm reservation: reserved becomes purchased. Called on PaymentSucceeded.
     */
    @Transactional
    public void confirm(String orderId) {
        List<StockReservation> items = reservations.findByOrderId(orderId);
        for (StockReservation r : items) {
            if (r.getStatus() == StockReservation.Status.RESERVED) {
                Inventory inv = inventory.findByIdForUpdate(r.getSku())
                        .orElseThrow(() -> new NotFoundException("SKU not found: " + r.getSku()));
                inv.setReservedQty(Math.max(0, inv.getReservedQty() - r.getQuantity()));
                inventory.save(inv);

                r.setStatus(StockReservation.Status.CONFIRMED);
                reservations.save(r);

                StockMovement m = new StockMovement();
                m.setSku(r.getSku());
                m.setDelta(-r.getQuantity());
                m.setReason("PURCHASE");
                m.setReferenceId(orderId);
                movements.save(m);
            }
        }
        log.info("Confirmed reservations for order {}", orderId);
    }

    /**
     * Admin manual adjustment (restock, loss, etc).
     */
    @Transactional
    public InventoryDto adjust(AdjustRequest req, String createdBy) {
        Inventory inv = inventory.findByIdForUpdate(req.sku())
                .orElseThrow(() -> new NotFoundException("SKU not found: " + req.sku()));
        int newQty = inv.getAvailableQty() + req.delta();
        if (newQty < 0) {
            throw new IllegalArgumentException("Adjustment would result in negative stock");
        }
        inv.setAvailableQty(newQty);
        inventory.save(inv);

        StockMovement m = new StockMovement();
        m.setSku(req.sku());
        m.setDelta(req.delta());
        m.setReason(req.reason() == null ? "ADJUSTMENT" : req.reason());
        m.setReferenceId(req.referenceId());
        m.setCreatedBy(createdBy);
        movements.save(m);

        return InventoryDto.from(inv);
    }

    /**
     * Create or update stock for a SKU (admin / seed).
     */
    @Transactional
    public InventoryDto upsert(String sku, String productId, int quantity) {
        Inventory inv = inventory.findById(sku).orElseGet(() -> {
            Inventory i = new Inventory();
            i.setSku(sku);
            i.setProductId(productId);
            i.setAvailableQty(0);
            i.setReservedQty(0);
            return i;
        });
        inv.setProductId(productId);
        inv.setAvailableQty(quantity);
        return InventoryDto.from(inventory.save(inv));
    }

    /**
     * Expire reservations that have passed TTL without confirmation.
     * Returns reserved stock to available.
     */
    @Transactional
    @Scheduled(fixedDelay = 60_000)
    public void expireReservations() {
        List<StockReservation> expired = reservations.findExpired(Instant.now());
        for (StockReservation r : expired) {
            Inventory inv = inventory.findByIdForUpdate(r.getSku()).orElse(null);
            if (inv == null) continue;
            inv.setAvailableQty(inv.getAvailableQty() + r.getQuantity());
            inv.setReservedQty(Math.max(0, inv.getReservedQty() - r.getQuantity()));
            inventory.save(inv);
            r.setStatus(StockReservation.Status.EXPIRED);
            reservations.save(r);
            log.info("Expired reservation for order {} sku {}", r.getOrderId(), r.getSku());
        }
    }

    private void publishEvent(String type, String aggregateId, Object payload) {
        var env = EventEnvelope.of(type, aggregateId, CorrelationContext.get(), payload);
        kafka.send(Topics.INVENTORY_EVENTS, aggregateId, env);
    }
}
