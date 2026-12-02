package com.store.inventory.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/**
 * An immutable record of a single stock adjustment. Movements are append-only:
 * they are never updated or deleted, which gives the inventory an audit trail
 * (received stock, sold stock, corrections) alongside the current quantity on
 * {@link Product}.
 *
 * <p>Each movement records its business type, the actor who made it, and an
 * optional idempotency key. The key is unique so retrying an adjustment cannot
 * apply it twice.</p>
 */
@Entity
@Table(name = "stock_movements",
        indexes = @Index(name = "idx_stock_movements_product_created",
                columnList = "product_id, created_at"))
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(name = "delta", nullable = false)
    private int delta;

    @Enumerated(EnumType.STRING)
    @Column(name = "movement_type", nullable = false, length = 32)
    private StockMovementType type;

    @Column(name = "actor", nullable = false, length = 100)
    private String actor;

    @Column(name = "reason", nullable = false, length = 200)
    private String reason;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "resulting_quantity", nullable = false)
    private int resultingQuantity;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** JPA no-arg constructor. */
    protected StockMovement() {
    }

    public StockMovement(Long productId, int delta, StockMovementType type, String actor,
                         String reason, String idempotencyKey, int resultingQuantity,
                         Instant createdAt) {
        if (productId == null) {
            throw new InvalidProductException("stock movement must reference a product");
        }
        if (delta == 0) {
            throw new InvalidProductException("stock movement delta must not be zero");
        }
        if (resultingQuantity < 0) {
            throw new InvalidProductException("resulting quantity must not be negative");
        }
        this.productId = productId;
        this.delta = delta;
        this.type = type == null ? StockMovementType.ADJUSTMENT : type;

        String normalizedActor = actor == null ? "" : actor.trim();
        if (normalizedActor.isEmpty()) {
            normalizedActor = "system";
        }
        if (normalizedActor.length() > 100) {
            throw new InvalidProductException("actor must be at most 100 characters");
        }
        this.actor = normalizedActor;

        String normalizedReason = reason == null ? "" : reason.trim();
        if (normalizedReason.length() > 200) {
            throw new InvalidProductException("reason must be at most 200 characters");
        }
        this.reason = normalizedReason;

        String normalizedKey = idempotencyKey == null ? null : idempotencyKey.trim();
        if (normalizedKey != null && normalizedKey.isEmpty()) {
            normalizedKey = null;
        }
        if (normalizedKey != null && normalizedKey.length() > 100) {
            throw new InvalidProductException("idempotency key must be at most 100 characters");
        }
        this.idempotencyKey = normalizedKey;

        this.resultingQuantity = resultingQuantity;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public int getDelta() {
        return delta;
    }

    public StockMovementType getType() {
        return type;
    }

    public String getActor() {
        return actor;
    }

    public String getReason() {
        return reason;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public int getResultingQuantity() {
        return resultingQuantity;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "StockMovement{id=" + id + ", productId=" + productId + ", delta=" + delta +
                ", type=" + type + ", actor='" + actor + "', reason='" + reason +
                "', idempotencyKey='" + idempotencyKey + "', resultingQuantity=" + resultingQuantity +
                ", createdAt=" + createdAt + '}';
    }
}
