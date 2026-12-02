package com.store.inventory.product;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Append-only persistence for {@link StockMovement}. Movements are listed
 * newest first; the id is used as a tie-breaker when timestamps are equal.
 */
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    Page<StockMovement> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);

    boolean existsByProductId(Long productId);

    Optional<StockMovement> findByIdempotencyKey(String idempotencyKey);
}
