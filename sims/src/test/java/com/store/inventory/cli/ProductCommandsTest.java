package com.store.inventory.cli;

import com.store.inventory.product.ProductService;
import com.store.inventory.product.StockMovementType;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.shell.command.CommandCatalog;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:inventory-cli-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class ProductCommandsTest {

    @Autowired
    private CommandCatalog catalog;

    @Autowired
    private ProductService service;

    private ProductCommands commands;

    @BeforeEach
    void setUp() {
        commands = new ProductCommands(service);
    }

    @Test
    void registersInventoryCommands() {
        assertThat(catalog.getRegistrations())
                .containsKeys("add", "update", "update-quantity", "list", "search", "remove",
                        "adjust-stock", "stock-history", "archive", "unarchive");
    }

    @Test
    void addsListsAndSearchesProducts() {
        assertThat(commands.add("Widget", "A basic widget", new BigDecimal("9.99"), 5))
                .contains("Added product Widget");

        assertThat(commands.list())
                .contains("ID")
                .contains("Widget")
                .contains("9.99")
                .contains("5");

        assertThat(commands.search("wid"))
                .contains("Widget");
    }

    @Test
    void addsProductWithDefaultQuantity() {
        assertThat(commands.add("Widget", null, new BigDecimal("9.99"), null))
                .contains("Added product Widget");

        assertThat(service.findByName("Widget").getQuantity()).isZero();
    }

    @Test
    void updatesQuantityToZero() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.updateQuantity("Widget", 0))
                .contains("Updated product Widget");
        assertThat(service.findByName("Widget").getQuantity()).isZero();
    }

    @Test
    void updatesDetailsAndClearsDescription() {
        commands.add("Widget", "A basic widget", new BigDecimal("9.99"), 5);

        assertThat(commands.update("Widget", "Widget Pro", "", new BigDecimal("12.50"), 3))
                .contains("Updated product Widget Pro");

        assertThat(service.findByName("Widget Pro").getDescription()).isEmpty();
        assertThat(service.findByName("Widget Pro").getPrice()).isEqualByComparingTo("12.50");
    }

    @Test
    void reportsNoChangesWhenUpdateHasNoFields() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.update("Widget", null, null, null, null))
                .isEqualTo("No changes supplied.");
    }

    @Test
    void reportsDuplicateOnAdd() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.add("widget", null, new BigDecimal("1.00"), 1))
                .startsWith("Could not add product:")
                .contains("already exists");
    }

    @Test
    void removesProduct() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.remove("Widget")).isEqualTo("Removed product Widget.");
        assertThatThrownBy(() -> service.findByName("Widget"))
                .isInstanceOf(com.store.inventory.product.ProductNotFoundException.class);
    }

    @Test
    void reportsMissingProductOnRemove() {
        assertThat(commands.remove("Missing")).startsWith("Could not remove product:");
    }

    @Test
    void adjustsStockAndShowsHistory() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.adjustStock("Widget", 3, null, "delivery", null))
                .contains("quantity is now 8");
        assertThat(commands.stockHistory("Widget", 10))
                .contains("DELTA")
                .contains("delivery")
                .contains("8");
    }

    @Test
    void rejectsStockAdjustmentBelowZero() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.adjustStock("Widget", -6, null, "shrink", null))
                .startsWith("Could not adjust stock:")
                .contains("negative");
    }

    @Test
    void rejectsZeroStockAdjustment() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.adjustStock("Widget", 0, null, "noop", null))
                .startsWith("Could not adjust stock:")
                .contains("zero");
    }

    @Test
    void reportsMissingHistory() {
        assertThat(commands.stockHistory("Missing", 5))
                .startsWith("Could not load stock history:");
    }

    @Test
    void rejectsRemovingProductWithStockHistory() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);
        commands.adjustStock("Widget", 1, null, "delivery", null);

        assertThat(commands.remove("Widget"))
                .startsWith("Could not remove product:")
                .contains("stock movements");
    }

    @Test
    void archivesAndUnarchivesProduct() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.archive("Widget"))
                .isEqualTo("Archived product Widget.");
        assertThat(commands.list()).isEqualTo("The inventory is empty.");
        assertThat(commands.search("wid")).startsWith("No products matched");

        assertThat(commands.unarchive("Widget"))
                .isEqualTo("Unarchived product Widget.");
        assertThat(commands.list()).contains("Widget");
    }

    @Test
    void recordsMovementTypeActorAndIdempotency() {
        commands.add("Widget", null, new BigDecimal("9.99"), 5);

        assertThat(commands.adjustStock("Widget", 2, StockMovementType.RECEIPT, "delivery", "cli-key"))
                .contains("quantity is now 7");
        assertThat(commands.adjustStock("Widget", 2, StockMovementType.RECEIPT, "delivery", "cli-key"))
                .contains("quantity is now 7");
        assertThat(commands.stockHistory("Widget", 10))
                .contains("RECEIPT")
                .contains("cli")
                .contains("delivery");
    }

    @Test
    void reportsMissingProductOnArchive() {
        assertThat(commands.archive("Missing"))
                .startsWith("Could not archive product:");
        assertThat(commands.unarchive("Missing"))
                .startsWith("Could not unarchive product:");
    }
}
