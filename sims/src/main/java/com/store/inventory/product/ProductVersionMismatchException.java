package com.store.inventory.product;

/**
 * Thrown when an {@code If-Match} precondition does not match the current
 * optimistic-locking version of a product.
 */
public class ProductVersionMismatchException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProductVersionMismatchException(Long id, long expectedVersion, long actualVersion) {
        super("Product with id " + id + " has version " + actualVersion +
                " but If-Match requested version " + expectedVersion);
    }
}
