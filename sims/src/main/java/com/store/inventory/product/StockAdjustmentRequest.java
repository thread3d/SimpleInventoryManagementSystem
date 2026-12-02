package com.store.inventory.product;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for a stock adjustment. A positive delta adds stock, a
 * negative delta removes it; a zero delta is rejected because it would create
 * a meaningless movement. The resulting quantity must not become negative.
 */
public record StockAdjustmentRequest(
        @NotNull(message = "delta must be supplied")
        Integer delta,

        @Size(max = 200, message = "reason must be at most 200 characters")
        String reason) {
}
