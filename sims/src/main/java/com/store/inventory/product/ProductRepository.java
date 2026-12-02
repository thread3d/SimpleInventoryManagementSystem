package com.store.inventory.product;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence access for {@link Product}. Spring Data derives most query
 * implementations from the method names, keeping repository code declarative.
 * Archived products are excluded from list and search queries.
 */
public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Finds a product by its normalized, case-insensitive name key. */
    Optional<Product> findByNameKey(String nameKey);

    /** Returns whether a product with this normalized name key exists. */
    boolean existsByNameKey(String nameKey);

    /** Returns non-archived products ordered by name, for the CLI listing. */
    List<Product> findAllByArchivedFalseOrderByNameAsc();

    /** Returns a page of non-archived products. */
    Page<Product> findByArchivedFalse(Pageable pageable);

    /**
     * Case-insensitive substring search over non-archived products. The caller
     * escapes SQL LIKE wildcards and supplies the surrounding {@code %}
     * characters in {@code pattern}; {@code !} is used as the escape character.
     */
    @Query("select p from Product p where p.archived = false "
            + "and lower(p.name) like :pattern escape '!' order by p.name asc")
    List<Product> searchByName(@Param("pattern") String pattern);

    /** Paged variant of {@link #searchByName(String)}. */
    @Query("select p from Product p where p.archived = false "
            + "and lower(p.name) like :pattern escape '!'")
    Page<Product> searchPageByName(@Param("pattern") String pattern, Pageable pageable);
}
