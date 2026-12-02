package com.store.inventory.product;

import java.time.Instant;

/**
 * API representation of a stock movement.
 */
public record StockMovementResponse(
        Long id,
        Long productId,
        int delta,
        StockMovementType type,
        String actor,
        String reason,
        String idempotencyKey,
        int resultingQuantity,
        Instant createdAt) {

    public static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(
                movement.getId(),
                movement.getProductId(),
                movement.getDelta(),
                movement.getType(),
                movement.getActor(),
                movement.getReason(),
                movement.getIdempotencyKey(),
                movement.getResultingQuantity(),
                movement.getCreatedAt());
    }
}
