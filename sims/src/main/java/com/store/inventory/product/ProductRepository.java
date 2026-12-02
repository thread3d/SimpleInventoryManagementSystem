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
 */
public interface ProductRepository extends JpaRepository<Product, Long> {

    /** Finds a product by its normalized, case-insensitive name key. */
    Optional<Product> findByNameKey(String nameKey);

    /** Returns whether a product with this normalized name key exists. */
    boolean existsByNameKey(String nameKey);

    /** Returns all products ordered by name, for the CLI listing. */
    List<Product> findAllByOrderByNameAsc();

    /**
     * Case-insensitive substring search. The caller escapes SQL LIKE wildcards
     * and supplies the surrounding {@code %} characters in {@code pattern};
     * {@code !} is used as the escape character so that a search for "%" or
     * "_" matches those characters literally.
     */
    @Query("select p from Product p where lower(p.name) like :pattern escape '!' order by p.name asc")
    List<Product> searchByName(@Param("pattern") String pattern);

    /** Paged variant of {@link #searchByName(String)}; sorting comes from the page request. */
    @Query("select p from Product p where lower(p.name) like :pattern escape '!'")
    Page<Product> searchPageByName(@Param("pattern") String pattern, Pageable pageable);
}
