package com.store.inventory.product;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for a stock adjustment. A positive delta adds stock, a
 * negative delta removes it; a zero delta is rejected because it would create
 * a meaningless movement. The resulting quantity must not become negative.
 *
 * <p>{@code type} defaults to {@code ADJUSTMENT} when omitted. An optional
 * {@code idempotencyKey} makes retries safe: a repeated key does not apply the
 * adjustment twice.</p>
 */
public record StockAdjustmentRequest(
        @NotNull(message = "delta must be supplied")
        Integer delta,

        StockMovementType type,

        @Size(max = 200, message = "reason must be at most 200 characters")
        String reason,

        @Size(max = 100, message = "idempotency key must be at most 100 characters")
        String idempotencyKey) {

    /** Convenience constructor for callers that do not use type or idempotency. */
    public StockAdjustmentRequest(Integer delta, String reason) {
        this(delta, null, reason, null);
    }
}
