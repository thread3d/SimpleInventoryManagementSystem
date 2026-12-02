package com.store.inventory.product;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * API representation of a product. Serialised to JSON for REST clients and
 * rendered as a table row for the interactive shell.
 */
public record ProductResponse(
        Long id,
        String name,
        String description,
        BigDecimal price,
        int quantity,
        long version,
        Instant createdAt,
        Instant updatedAt,
        boolean archived) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                product.getQuantity(),
                product.getVersion(),
                product.getCreatedAt(),
                product.getUpdatedAt(),
                product.isArchived());
    }
}
