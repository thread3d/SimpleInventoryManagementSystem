package com.store.inventory.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Payload for partial updates (HTTP PATCH). Every field is optional; the
 * service applies only the fields that were supplied by the caller. When a
 * name is supplied it must contain at least one non-whitespace character.
 */
public record ProductUpdateRequest(
        @Size(max = 120, message = "name must be at most 120 characters")
        @Pattern(regexp = "(?s).*\\S.*", message = "name must not be blank")
        String name,

        @Size(max = 500, message = "description must be at most 500 characters")
        String description,

        @DecimalMin(value = "0.01", message = "price must be positive")
        @Digits(integer = 10, fraction = 2, message = "price must have at most 2 decimal places")
        BigDecimal price,

        @PositiveOrZero(message = "quantity must not be negative")
        Integer quantity) {
}
