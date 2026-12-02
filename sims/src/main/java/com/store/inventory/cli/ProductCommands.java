package com.store.inventory.cli;

import com.store.inventory.product.DuplicateProductException;
import com.store.inventory.product.IdempotencyKeyConflictException;
import com.store.inventory.product.InvalidProductException;
import com.store.inventory.product.Product;
import com.store.inventory.product.ProductNotFoundException;
import com.store.inventory.product.ProductHasStockHistoryException;
import com.store.inventory.product.ProductRequest;
import com.store.inventory.product.ProductResponse;
import com.store.inventory.product.ProductService;
import com.store.inventory.product.ProductUpdateRequest;
import com.store.inventory.product.StockAdjustmentRequest;
import com.store.inventory.product.StockMovement;
import com.store.inventory.product.StockMovementType;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.shell.command.annotation.Command;
import org.springframework.shell.command.annotation.Option;
import org.springframework.shell.table.ArrayTableModel;
import org.springframework.shell.table.BorderStyle;
import org.springframework.shell.table.TableBuilder;

/**
 * Spring Shell commands implementing the inventory operations: add, update,
 * list, search and remove.
 */
@Command(group = "Inventory")
public class ProductCommands {

    private static final String[] HEADERS = {"ID", "NAME", "DESCRIPTION", "PRICE", "QUANTITY"};
    private static final String[] MOVEMENT_HEADERS =
            {"TIME", "TYPE", "DELTA", "ACTOR", "REASON", "QUANTITY AFTER"};
    private static final int TABLE_WIDTH = 120;
    private static final DateTimeFormatter MOVEMENT_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private final ProductService service;

    public ProductCommands(ProductService service) {
        this.service = service;
    }

    /**
     * Adds a new product to the inventory. Quantity defaults to zero when it is
     * omitted.
     */
    @Command(command = "add", description = "Add a new product to the inventory")
    public String add(
            @Option(longNames = "name", required = true, description = "Product name") String name,
            @Option(longNames = "description", description = "Free-text description") String description,
            @Option(longNames = "price", required = true, description = "Unit price") BigDecimal price,
            @Option(longNames = "quantity", description = "Units on hand (default 0)") Integer quantity) {
        try {
            Product saved = service.create(new ProductRequest(
                    name, description, price, quantity == null ? 0 : quantity));
            return "Added product " + saved.getName() + " (id=" + saved.getId() + ")";
        } catch (DuplicateProductException | InvalidProductException | DataIntegrityViolationException ex) {
            return "Could not add product: " + message(ex);
        }
    }

    /**
     * Updates the details of an existing product. Any option left out is
     * treated as "leave unchanged"; supplying an empty description clears it.
     */
    @Command(command = "update", description = "Update an existing product; omitted options stay unchanged")
    public String update(
            @Option(longNames = "name", required = true, description = "Current product name") String name,
            @Option(longNames = "new-name", description = "New product name") String newName,
            @Option(longNames = "description", description = "New description") String description,
            @Option(longNames = "price", description = "New unit price") BigDecimal price,
            @Option(longNames = "quantity", description = "New quantity") Integer quantity) {
        if (newName == null && description == null && price == null && quantity == null) {
            return "No changes supplied.";
        }
        try {
            Product found = service.findByName(name);
            Product updated = service.update(found.getId(),
                    new ProductUpdateRequest(newName, description, price, quantity));
            return "Updated product " + updated.getName() + ": " + updated;
        } catch (ProductNotFoundException | DuplicateProductException | InvalidProductException
                 | DataIntegrityViolationException ex) {
            return "Could not update product: " + message(ex);
        }
    }

    /**
     * Sets the quantity of an existing product. Unlike {@link #update}, zero is
     * a valid value here.
     */
    @Command(command = "update-quantity", description = "Set the quantity of a product")
    public String updateQuantity(
            @Option(longNames = "name", required = true, description = "Product name") String name,
            @Option(longNames = "quantity", required = true, description = "New quantity") Integer quantity) {
        return update(name, null, null, null, quantity);
    }

    /**
     * Adjusts stock by a positive or negative delta and records the movement.
     */
    @Command(command = "adjust-stock", description = "Adjust a product's quantity and record a stock movement")
    public String adjustStock(
            @Option(longNames = "name", required = true, description = "Product name") String name,
            @Option(longNames = "delta", required = true,
                    description = "Quantity change; negative removes stock") Integer delta,
            @Option(longNames = "type",
                    description = "Movement type: RECEIPT, SALE, ADJUSTMENT or RETURN") StockMovementType type,
            @Option(longNames = "reason", description = "Reason for the adjustment") String reason,
            @Option(longNames = "idempotency-key",
                    description = "Optional unique key that makes retries safe") String idempotencyKey) {
        try {
            Product found = service.findByName(name);
            Product updated = service.adjustStock(found.getId(),
                    new StockAdjustmentRequest(delta, type, reason, idempotencyKey), "cli");
            return "Adjusted " + updated.getName() + " by " + delta +
                    "; quantity is now " + updated.getQuantity() + ".";
        } catch (ProductNotFoundException | InvalidProductException | DataIntegrityViolationException
                 | IdempotencyKeyConflictException ex) {
            return "Could not adjust stock: " + message(ex);
        }
    }

    /**
     * Shows the most recent stock movements for a product, newest first.
     */
    @Command(command = "stock-history", description = "Show recent stock movements for a product")
    public String stockHistory(
            @Option(longNames = "name", required = true, description = "Product name") String name,
            @Option(longNames = "limit", description = "Maximum entries (default 20, max 100)") Integer limit) {
        try {
            Product product = service.findByName(name);
            int size = limit == null ? 20 : Math.max(1, Math.min(limit, 100));
            List<StockMovement> movements = service.findMovements(product.getId(), PageRequest.of(0, size))
                    .getContent();
            if (movements.isEmpty()) {
                return "No stock movements for " + product.getName() + ".";
            }
            return renderMovements(movements);
        } catch (ProductNotFoundException ex) {
            return "Could not load stock history: " + ex.getMessage();
        }
    }

    /**
     * Archives (retires) a product, hiding it from listings.
     */
    @Command(command = "archive", description = "Archive a product, hiding it from listings")
    public String archive(
            @Option(longNames = "name", required = true, description = "Product name") String name) {
        try {
            Product product = service.findByName(name);
            Product archived = service.archive(product.getId());
            return "Archived product " + archived.getName() + ".";
        } catch (ProductNotFoundException ex) {
            return "Could not archive product: " + ex.getMessage();
        }
    }

    /**
     * Restores an archived product to the active catalogue.
     */
    @Command(command = "unarchive", description = "Restore an archived product to the catalogue")
    public String unarchive(
            @Option(longNames = "name", required = true, description = "Product name") String name) {
        try {
            Product product = service.findByName(name);
            Product restored = service.unarchive(product.getId());
            return "Unarchived product " + restored.getName() + ".";
        } catch (ProductNotFoundException ex) {
            return "Could not unarchive product: " + ex.getMessage();
        }
    }

    /**
     * Lists every product in the inventory.
     */
    @Command(command = "list", description = "List all products in the inventory")
    public String list() {
        List<ProductResponse> products = responses(service.findAll());
        if (products.isEmpty()) {
            return "The inventory is empty.";
        }
        return render(products);
    }

    /**
     * Searches for products by name.
     */
    @Command(command = "search", description = "Search for products by name")
    public String search(
            @Option(longNames = "name", required = true, description = "Search text") String name) {
        List<ProductResponse> products = responses(service.search(name));
        if (products.isEmpty()) {
            return "No products matched '" + name + "'.";
        }
        return render(products);
    }

    /**
     * Removes a product from the inventory.
     */
    @Command(command = "remove", description = "Remove a product from the inventory")
    public String remove(
            @Option(longNames = "name", required = true, description = "Product name") String name) {
        try {
            Product product = service.findByName(name);
            service.deleteById(product.getId());
            return "Removed product " + product.getName() + ".";
        } catch (ProductNotFoundException | ProductHasStockHistoryException ex) {
            return "Could not remove product: " + ex.getMessage();
        }
    }

    private List<ProductResponse> responses(List<Product> products) {
        return products.stream().map(ProductResponse::from).toList();
    }

    private String render(List<ProductResponse> products) {
        Object[][] data = new Object[products.size() + 1][];
        data[0] = padded(HEADERS);
        for (int i = 0; i < products.size(); i++) {
            ProductResponse product = products.get(i);
            data[i + 1] = padded(new Object[] {
                    product.id(),
                    product.name(),
                    product.description(),
                    product.price().toPlainString(),
                    product.quantity()
            });
        }
        return new TableBuilder(new ArrayTableModel(data))
                .addHeaderAndVerticalsBorders(BorderStyle.fancy_light)
                .build()
                .render(TABLE_WIDTH);
    }

    private Object[] padded(Object[] row) {
        Object[] padded = new Object[row.length];
        for (int i = 0; i < row.length; i++) {
            padded[i] = " " + row[i] + " ";
        }
        return padded;
    }

    private String renderMovements(List<StockMovement> movements) {
        Object[][] data = new Object[movements.size() + 1][];
        data[0] = padded(MOVEMENT_HEADERS);
        for (int i = 0; i < movements.size(); i++) {
            StockMovement movement = movements.get(i);
            data[i + 1] = padded(new Object[] {
                    MOVEMENT_TIME.format(movement.getCreatedAt()),
                    movement.getType(),
                    movement.getDelta(),
                    movement.getActor(),
                    movement.getReason(),
                    movement.getResultingQuantity()
            });
        }
        return new TableBuilder(new ArrayTableModel(data))
                .addHeaderAndVerticalsBorders(BorderStyle.fancy_light)
                .build()
                .render(TABLE_WIDTH);
    }

    private String message(RuntimeException ex) {
        return ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
    }
}
