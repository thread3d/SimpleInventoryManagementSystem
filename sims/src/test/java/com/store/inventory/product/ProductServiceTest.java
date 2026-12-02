package com.store.inventory.product;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:inventory-service-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class ProductServiceTest {

    @Autowired
    private ProductService service;

    @Autowired
    private ProductRepository repository;

    private ProductRequest request(String name) {
        return new ProductRequest(name, "A basic widget", new BigDecimal("9.99"), 10);
    }

    @Test
    void createsProduct() {
        Product created = service.create(request("Widget"));

        assertThat(created.getId()).isNotNull();
        assertThat(created.getName()).isEqualTo("Widget");
        assertThat(created.getPrice()).isEqualByComparingTo("9.99");
        assertThat(created.getQuantity()).isEqualTo(10);
        assertThat(created.getCreatedAt()).isNotNull();
        assertThat(created.getUpdatedAt()).isNotNull();
        assertThat(repository.findById(created.getId())).isPresent();
    }

    @Test
    void rejectsDuplicateNameIgnoringCase() {
        service.create(request("Widget"));

        assertThatThrownBy(() -> service.create(request("widget")))
                .isInstanceOf(DuplicateProductException.class);
    }

    @Test
    void rejectsDuplicateNameAfterTrimming() {
        service.create(request("Widget"));

        assertThatThrownBy(() -> service.create(request("  widget  ")))
                .isInstanceOf(DuplicateProductException.class);
    }

    @Test
    void databaseEnforcesCaseInsensitiveNameUniqueness() {
        repository.saveAndFlush(new Product("Widget", "", new BigDecimal("1.00"), 1));

        assertThatThrownBy(() -> repository.saveAndFlush(
                new Product("widget", "", new BigDecimal("1.00"), 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void updatesQuantityOnly() {
        Product created = service.create(request("Widget"));

        Product updated = service.update(created.getId(),
                new ProductUpdateRequest(null, null, null, 3));
        repository.flush();

        assertThat(updated.getQuantity()).isEqualTo(3);
        assertThat(updated.getPrice()).isEqualByComparingTo("9.99");
        assertThat(updated.getVersion()).isPositive();
    }

    @Test
    void updatesQuantityToZero() {
        Product created = service.create(request("Widget"));

        Product updated = service.update(created.getId(),
                new ProductUpdateRequest(null, null, null, 0));

        assertThat(updated.getQuantity()).isZero();
    }

    @Test
    void rejectsUpdateOfMissingProduct() {
        assertThatThrownBy(() -> service.update(999L,
                new ProductUpdateRequest(null, null, null, 1)))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void rejectsRenameToExistingName() {
        Product widget = service.create(request("Widget"));
        service.create(request("Gadget"));

        assertThatThrownBy(() -> service.update(widget.getId(),
                new ProductUpdateRequest("gadget", null, null, null)))
                .isInstanceOf(DuplicateProductException.class);
    }

    @Test
    void rejectsBlankRename() {
        Product created = service.create(request("Widget"));

        assertThatThrownBy(() -> service.update(created.getId(),
                new ProductUpdateRequest("   ", null, null, null)))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void findsProductByNameIgnoringCase() {
        service.create(request("Widget"));

        assertThat(service.findByName("widget").getName()).isEqualTo("Widget");
    }

    @Test
    void searchReturnsMatchingProductsInNameOrder() {
        service.create(request("Widget Pro"));
        service.create(request("Widget"));

        List<Product> matches = service.search("widget");

        assertThat(matches).extracting(Product::getName)
                .containsExactly("Widget", "Widget Pro");
    }

    @Test
    void searchTreatsLikeWildcardsLiterally() {
        service.create(request("100% Cotton"));
        service.create(request("Gadget"));

        assertThat(service.search("%"))
                .extracting(Product::getName)
                .containsExactly("100% Cotton");
        assertThat(service.search("_")).isEmpty();
    }

    @Test
    void deletesProduct() {
        Product created = service.create(request("Widget"));

        service.deleteById(created.getId());

        assertThat(repository.findById(created.getId())).isEmpty();
        assertThat(service.search("")).isEmpty();
    }

    @Test
    void rejectsDeletionOfMissingProduct() {
        assertThatThrownBy(() -> service.deleteById(999L))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void rejectsPriceThatRoundsToZero() {
        assertThatThrownBy(() -> service.create(
                new ProductRequest("Bad", "", new BigDecimal("0.004"), 1)))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void adjustsStockAndRecordsMovement() {
        Product created = service.create(request("Widget"));

        Product adjusted = service.adjustStock(created.getId(),
                new StockAdjustmentRequest(5, "delivery"));
        repository.flush();

        assertThat(adjusted.getQuantity()).isEqualTo(15);
        Page<StockMovement> movements = service.findMovements(
                created.getId(), PageRequest.of(0, 10));
        assertThat(movements.getTotalElements()).isEqualTo(1);

        StockMovement movement = movements.getContent().get(0);
        assertThat(movement.getProductId()).isEqualTo(created.getId());
        assertThat(movement.getDelta()).isEqualTo(5);
        assertThat(movement.getResultingQuantity()).isEqualTo(15);
        assertThat(movement.getReason()).isEqualTo("delivery");
        assertThat(movement.getType()).isEqualTo(StockMovementType.ADJUSTMENT);
        assertThat(movement.getActor()).isEqualTo("system");
        assertThat(movement.getIdempotencyKey()).isNull();
        assertThat(movement.getCreatedAt()).isNotNull();
    }

    @Test
    void adjustsStockDownToZero() {
        Product created = service.create(request("Widget"));

        Product adjusted = service.adjustStock(created.getId(),
                new StockAdjustmentRequest(-10, "sold out"));

        assertThat(adjusted.getQuantity()).isZero();
        assertThat(service.findMovements(created.getId(), PageRequest.of(0, 10))
                .getContent())
                .extracting(StockMovement::getDelta)
                .containsExactly(-10);
    }

    @Test
    void rejectsStockAdjustmentBelowZero() {
        Product created = service.create(request("Widget"));

        assertThatThrownBy(() -> service.adjustStock(created.getId(),
                new StockAdjustmentRequest(-11, "shrink")))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("negative");

        assertThat(service.findMovements(created.getId(), PageRequest.of(0, 10))
                .getTotalElements()).isZero();
        assertThat(service.findById(created.getId()).getQuantity()).isEqualTo(10);
    }

    @Test
    void rejectsZeroDelta() {
        Product created = service.create(request("Widget"));

        assertThatThrownBy(() -> service.adjustStock(created.getId(),
                new StockAdjustmentRequest(0, "noop")))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("zero");
    }

    @Test
    void rejectsMissingDelta() {
        Product created = service.create(request("Widget"));

        assertThatThrownBy(() -> service.adjustStock(created.getId(),
                new StockAdjustmentRequest(null, "noop")))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("supplied");
    }

    @Test
    void rejectsStockAdjustmentForMissingProduct() {
        assertThatThrownBy(() -> service.adjustStock(999L,
                new StockAdjustmentRequest(1, "delivery")))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void movementHistoryIsNewestFirst() {
        Product created = service.create(request("Widget"));

        service.adjustStock(created.getId(), new StockAdjustmentRequest(1, "first"));
        service.adjustStock(created.getId(), new StockAdjustmentRequest(2, "second"));

        assertThat(service.findMovements(created.getId(), PageRequest.of(0, 10))
                .getContent())
                .extracting(StockMovement::getDelta)
                .containsExactly(2, 1);
    }

    @Test
    void movementHistoryRejectsMissingProduct() {
        assertThatThrownBy(() -> service.findMovements(999L, PageRequest.of(0, 10)))
                .isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void rejectsDeletingProductWithStockHistory() {
        Product created = service.create(request("Widget"));
        service.adjustStock(created.getId(), new StockAdjustmentRequest(1, "delivery"));

        assertThatThrownBy(() -> service.deleteById(created.getId()))
                .isInstanceOf(ProductHasStockHistoryException.class);

        assertThat(service.findById(created.getId()).getId()).isEqualTo(created.getId());
    }

    @Test
    void stockAdjustmentIncrementsVersion() {
        Product created = service.create(request("Widget"));

        Product adjusted = service.adjustStock(created.getId(),
                new StockAdjustmentRequest(1, "delivery"));
        repository.flush();

        assertThat(adjusted.getVersion()).isPositive();
    }

    @Test
    void recordsMovementTypeAndActor() {
        Product created = service.create(request("Widget"));

        service.adjustStock(created.getId(),
                new StockAdjustmentRequest(5, StockMovementType.RECEIPT, "delivery", null),
                "alice");

        StockMovement movement = service.findMovements(created.getId(), PageRequest.of(0, 10))
                .getContent().get(0);
        assertThat(movement.getType()).isEqualTo(StockMovementType.RECEIPT);
        assertThat(movement.getActor()).isEqualTo("alice");
    }

    @Test
    void idempotentRetryDoesNotDoubleApply() {
        Product created = service.create(request("Widget"));
        StockAdjustmentRequest request = new StockAdjustmentRequest(
                5, StockMovementType.RECEIPT, "delivery", "key-1");

        Product first = service.adjustStock(created.getId(), request, "alice");
        Product retry = service.adjustStock(created.getId(), request, "alice");
        repository.flush();

        assertThat(first.getQuantity()).isEqualTo(15);
        assertThat(retry.getQuantity()).isEqualTo(15);
        assertThat(service.findMovements(created.getId(), PageRequest.of(0, 10))
                .getTotalElements()).isEqualTo(1);
    }

    @Test
    void idempotencyKeyCannotBeReusedForAnotherProduct() {
        Product first = service.create(request("Widget"));
        Product second = service.create(request("Gadget"));
        service.adjustStock(first.getId(),
                new StockAdjustmentRequest(1, StockMovementType.RECEIPT, "delivery", "shared"),
                "alice");

        assertThatThrownBy(() -> service.adjustStock(second.getId(),
                new StockAdjustmentRequest(1, StockMovementType.RECEIPT, "delivery", "shared"),
                "alice"))
                .isInstanceOf(IdempotencyKeyConflictException.class);
    }

    @Test
    void archiveHidesProductFromListAndSearch() {
        Product created = service.create(request("Widget"));

        Product archived = service.archive(created.getId());

        assertThat(archived.isArchived()).isTrue();
        assertThat(service.findAll()).isEmpty();
        assertThat(service.search("widget")).isEmpty();
        assertThat(service.findAll(PageRequest.of(0, 10)).getTotalElements()).isZero();
        assertThat(service.findById(created.getId()).isArchived()).isTrue();
    }

    @Test
    void unarchiveRestoresProduct() {
        Product created = service.create(request("Widget"));
        service.archive(created.getId());

        Product restored = service.unarchive(created.getId());

        assertThat(restored.isArchived()).isFalse();
        assertThat(service.findAll()).extracting(Product::getName)
                .containsExactly("Widget");
        assertThat(service.search("wid")).hasSize(1);
    }

    @Test
    void archivedProductCannotBeUpdated() {
        Product created = service.create(request("Widget"));
        service.archive(created.getId());

        assertThatThrownBy(() -> service.update(created.getId(),
                new ProductUpdateRequest(null, null, null, 1)))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("archived");
    }

    @Test
    void archivedProductCannotBeAdjusted() {
        Product created = service.create(request("Widget"));
        service.archive(created.getId());

        assertThatThrownBy(() -> service.adjustStock(created.getId(),
                new StockAdjustmentRequest(1, "delivery")))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("archived");
    }
}
