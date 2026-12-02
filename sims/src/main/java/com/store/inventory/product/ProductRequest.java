package com.store.inventory.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Request payload used to create a product.
 *
 * <p>Keeping the wire format separate from the JPA entity means the API can
 * evolve without leaking persistence concerns, and lets Bean Validation
 * enforce the rules at the boundary before any database work happens.</p>
 */
public record ProductRequest(
        @NotBlank(message = "name must not be blank")
        @Size(max = 120, message = "name must be at most 120 characters")
        String name,

        @Size(max = 500, message = "description must be at most 500 characters")
        String description,

        @NotNull(message = "price must be supplied")
        @DecimalMin(value = "0.01", message = "price must be positive")
        @Digits(integer = 10, fraction = 2, message = "price must have at most 2 decimal places")
        BigDecimal price,

        @PositiveOrZero(message = "quantity must not be negative")
        int quantity) {
}
