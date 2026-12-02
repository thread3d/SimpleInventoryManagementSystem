package com.store.inventory.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

    @Column(name = "reason", nullable = false, length = 200)
    private String reason;

    @Column(name = "resulting_quantity", nullable = false)
    private int resultingQuantity;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** JPA no-arg constructor. */
    protected StockMovement() {
    }

    public StockMovement(Long productId, int delta, String reason, int resultingQuantity, Instant createdAt) {
        if (productId == null) {
            throw new InvalidProductException("stock movement must reference a product");
        }
        if (delta == 0) {
            throw new InvalidProductException("stock movement delta must not be zero");
        }
        if (resultingQuantity < 0) {
            throw new InvalidProductException("resulting quantity must not be negative");
        }
        String normalizedReason = reason == null ? "" : reason.trim();
        if (normalizedReason.length() > 200) {
            throw new InvalidProductException("reason must be at most 200 characters");
        }
        this.productId = productId;
        this.delta = delta;
        this.reason = normalizedReason;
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

    public String getReason() {
        return reason;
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
                ", reason='" + reason + "', resultingQuantity=" + resultingQuantity +
                ", createdAt=" + createdAt + '}';
    }
}
