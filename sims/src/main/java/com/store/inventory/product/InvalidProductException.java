package com.store.inventory.product;

/**
 * Thrown when a product violates a domain invariant, for example a blank name
 * or a price that is not positive. Extends {@link IllegalArgumentException} so
 * callers that only care about "bad input" can catch the broader type.
 */
public class InvalidProductException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public InvalidProductException(String message) {
        super(message);
    }
}
