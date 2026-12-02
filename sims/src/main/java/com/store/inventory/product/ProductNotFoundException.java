package com.store.inventory.product;

/**
 * Thrown when an operation references a product that does not exist.
 */
public class ProductNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProductNotFoundException(Long id) {
        super("Product with id " + id + " was not found");
    }

    public ProductNotFoundException(String name) {
        super("Product with name '" + name + "' was not found");
    }
}
