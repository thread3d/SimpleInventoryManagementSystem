package com.store.inventory.product;

/**
 * Thrown when a product name is already taken. Product names are treated as
 * unique identifiers within the inventory, compared case-insensitively.
 */
public class DuplicateProductException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DuplicateProductException(String name) {
        super("A product named '" + name + "' already exists");
    }
}
