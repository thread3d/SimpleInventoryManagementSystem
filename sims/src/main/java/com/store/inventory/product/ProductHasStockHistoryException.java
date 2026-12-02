package com.store.inventory.product;

/**
 * Thrown when a product with an existing stock-movement history is deleted.
 * The history is an audit trail, so the product must be retired without
 * destroying its movements.
 */
public class ProductHasStockHistoryException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ProductHasStockHistoryException(Long id) {
        super("Product with id " + id + " has stock movements and cannot be deleted");
    }
}
