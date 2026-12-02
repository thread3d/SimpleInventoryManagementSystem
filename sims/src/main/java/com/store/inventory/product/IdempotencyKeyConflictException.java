package com.store.inventory.product;

/**
 * Thrown when an idempotency key was already used for a different product.
 */
public class IdempotencyKeyConflictException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public IdempotencyKeyConflictException(String idempotencyKey) {
        super("Idempotency key '" + idempotencyKey + "' was already used for a different product");
    }
}
