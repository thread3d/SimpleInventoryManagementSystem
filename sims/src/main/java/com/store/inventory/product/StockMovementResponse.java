package com.store.inventory.product;

import java.time.Instant;

/**
 * API representation of a stock movement.
 */
public record StockMovementResponse(
        Long id,
        Long productId,
        int delta,
        String reason,
        int resultingQuantity,
        Instant createdAt) {

    public static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(
                movement.getId(),
                movement.getProductId(),
                movement.getDelta(),
                movement.getReason(),
                movement.getResultingQuantity(),
                movement.getCreatedAt());
    }
}
