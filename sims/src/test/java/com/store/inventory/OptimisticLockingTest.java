package com.store.inventory;

import com.store.inventory.product.Product;
import com.store.inventory.product.ProductRepository;
import com.store.inventory.product.ProductRequest;
import com.store.inventory.product.ProductService;
import com.store.inventory.product.ProductUpdateRequest;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:inventory-lock-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class OptimisticLockingTest {

    @Autowired
    private ProductService service;

    @Autowired
    private ProductRepository repository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @AfterEach
    void cleanUp() {
        repository.deleteAll();
    }

    @Test
    void staleUpdateIsRejected() {
        Product created = service.create(
                new ProductRequest("Lock Widget", "", new BigDecimal("1.00"), 5));
        TransactionTemplate tx = new TransactionTemplate(transactionManager);

        Product stale = tx.execute(status -> service.findById(created.getId()));
        tx.execute(status -> service.update(
                created.getId(), new ProductUpdateRequest(null, null, null, 6)));

        assertThatThrownBy(() -> tx.execute(status -> {
            stale.setQuantity(1);
            return repository.saveAndFlush(stale);
        })).isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
