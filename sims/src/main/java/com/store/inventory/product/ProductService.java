package com.store.inventory.product;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service coordinating repository access and business rules for
 * products. Write methods are transactional so a failed operation rolls back
 * completely, and all methods return domain objects; the web and CLI layers
 * are responsible for mapping them to their own representations.
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository repository;
    private final StockMovementRepository movementRepository;

    public ProductService(ProductRepository repository, StockMovementRepository movementRepository) {
        this.repository = repository;
        this.movementRepository = movementRepository;
    }

    /**
     * Creates a new product and returns the persisted instance.
     *
     * @throws DuplicateProductException if the name is already in use,
     *         compared case-insensitively after trimming
     */
    @Transactional
    public Product create(ProductRequest request) {
        String name = normalizeName(request.name());
        if (repository.existsByNameKey(nameKey(name))) {
            throw new DuplicateProductException(name);
        }
        Product saved = repository.save(
                new Product(name, request.description(), request.price(), request.quantity()));
        log.info("Created product id={} name='{}'", saved.getId(), saved.getName());
        return saved;
    }

    /**
     * Updates the mutable fields of an existing product. Only non-null fields
     * in the update payload are applied; a null field means "leave unchanged".
     */
    @Transactional
    public Product update(Long id, ProductUpdateRequest update) {
        return update(id, update, null);
    }

    /**
     * Updates a product, optionally enforcing an expected optimistic-locking
     * version (the {@code If-Match} precondition).
     *
     * @throws ProductVersionMismatchException if {@code expectedVersion} does
     *         not match the current version
     */
    @Transactional
    public Product update(Long id, ProductUpdateRequest update, Long expectedVersion) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        if (expectedVersion != null && product.getVersion() != expectedVersion.longValue()) {
            throw new ProductVersionMismatchException(id, expectedVersion, product.getVersion());
        }
        if (product.isArchived()) {
            throw new InvalidProductException("archived product cannot be updated; unarchive it first");
        }

        if (update.name() != null) {
            String newName = normalizeName(update.name());
            Optional<Product> conflicting = repository.findByNameKey(nameKey(newName));
            if (conflicting.isPresent() && !conflicting.get().getId().equals(product.getId())) {
                throw new DuplicateProductException(newName);
            }
            product.setName(newName);
        }
        if (update.description() != null) {
            product.setDescription(update.description());
        }
        if (update.price() != null) {
            product.setPrice(update.price());
        }
        if (update.quantity() != null) {
            product.setQuantity(update.quantity());
        }

        Product saved = repository.save(product);
        log.info("Updated product id={} name='{}'", saved.getId(), saved.getName());
        return saved;
    }

    /**
     * Returns the product with the given id.
     */
    @Transactional(readOnly = true)
    public Product findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    /**
     * Applies a stock adjustment and appends a movement to the ledger. A
     * negative delta removes stock; the resulting quantity must not become
     * negative. The product's optimistic-locking version protects concurrent
     * adjustments.
     *
     * @throws InvalidProductException if delta is zero, null, would overflow,
     *         or would make the quantity negative
     */
    @Transactional
    public Product adjustStock(Long productId, StockAdjustmentRequest request) {
        return adjustStock(productId, request, "system");
    }

    /**
     * Applies a stock adjustment on behalf of {@code actor}. If the request
     * carries an idempotency key that was already applied to the same product,
     * the current product is returned without appending another movement.
     *
     * @throws IdempotencyKeyConflictException if the key belongs to another product
     */
    @Transactional
    public Product adjustStock(Long productId, StockAdjustmentRequest request, String actor) {
        if (request == null || request.delta() == null) {
            throw new InvalidProductException("delta must be supplied");
        }
        if (request.delta() == 0) {
            throw new InvalidProductException("delta must not be zero");
        }

        String normalizedActor = normalizeActor(actor);
        String idempotencyKey = normalizeIdempotencyKey(request.idempotencyKey());
        if (idempotencyKey != null) {
            Optional<StockMovement> existing = movementRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                StockMovement movement = existing.get();
                if (!movement.getProductId().equals(productId)) {
                    throw new IdempotencyKeyConflictException(idempotencyKey);
                }
                return repository.findById(productId)
                        .orElseThrow(() -> new ProductNotFoundException(productId));
            }
        }

        Product product = repository.findById(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        if (product.isArchived()) {
            throw new InvalidProductException("archived product cannot be adjusted");
        }

        int newQuantity;
        try {
            newQuantity = Math.addExact(product.getQuantity(), request.delta());
        } catch (ArithmeticException ex) {
            throw new InvalidProductException("quantity is out of range");
        }
        product.setQuantity(newQuantity);

        Product saved = repository.save(product);
        StockMovementType type = request.type() == null
                ? StockMovementType.ADJUSTMENT
                : request.type();
        movementRepository.save(new StockMovement(
                productId, request.delta(), type, normalizedActor,
                request.reason(), idempotencyKey, newQuantity, Instant.now()));
        log.info("Adjusted stock id={} delta={} type={} actor={} quantity={}",
                productId, request.delta(), type, normalizedActor, newQuantity);
        return saved;
    }

    /**
     * Returns the movement history for a product, newest first. The product
     * must exist even when it has no movements.
     */
    @Transactional(readOnly = true)
    public Page<StockMovement> findMovements(Long productId, Pageable pageable) {
        if (!repository.existsById(productId)) {
            throw new ProductNotFoundException(productId);
        }
        return movementRepository.findByProductIdOrderByCreatedAtDescIdDesc(productId, pageable);
    }

    /**
     * Returns the product with the given exact name, ignoring case.
     */
    @Transactional(readOnly = true)
    public Product findByName(String name) {
        String normalized = normalizeName(name);
        return repository.findByNameKey(nameKey(normalized))
                .orElseThrow(() -> new ProductNotFoundException(normalized));
    }

    /**
     * Returns all products matching the given search text, or all products
     * ordered by name when the text is blank.
     */
    @Transactional(readOnly = true)
    public List<Product> search(String name) {
        if (name == null || name.trim().isEmpty()) {
            return repository.findAllByArchivedFalseOrderByNameAsc();
        }
        String pattern = "%" + escapeLike(name.trim()).toLowerCase(Locale.ROOT) + "%";
        return repository.searchByName(pattern);
    }

    /**
     * Returns a page of products. Sorting and paging come from the page
     * request; the web layer defaults to name ascending.
     */
    @Transactional(readOnly = true)
    public Page<Product> findAll(Pageable pageable) {
        return repository.findByArchivedFalse(pageable);
    }

    /**
     * Returns a page of products matching the search text, or a page of all
     * products when the text is blank.
     */
    @Transactional(readOnly = true)
    public Page<Product> search(String name, Pageable pageable) {
        if (name == null || name.trim().isEmpty()) {
            return repository.findByArchivedFalse(pageable);
        }
        String pattern = "%" + escapeLike(name.trim()).toLowerCase(Locale.ROOT) + "%";
        return repository.searchPageByName(pattern, pageable);
    }

    /**
     * Returns all products ordered by name, for the CLI listing.
     */
    @Transactional(readOnly = true)
    public List<Product> findAll() {
        return repository.findAllByArchivedFalseOrderByNameAsc();
    }

    /**
     * Archives (retires) a product. Archived products keep their id and stock
     * history but are hidden from list and search results. Idempotent.
     */
    @Transactional
    public Product archive(Long id) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        if (!product.isArchived()) {
            product.setArchived(true);
            product = repository.save(product);
            log.info("Archived product id={} name='{}'", id, product.getName());
        }
        return product;
    }

    /**
     * Restores an archived product to the active catalogue. Idempotent.
     */
    @Transactional
    public Product unarchive(Long id) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        if (product.isArchived()) {
            product.setArchived(false);
            product = repository.save(product);
            log.info("Unarchived product id={} name='{}'", id, product.getName());
        }
        return product;
    }

    /**
     * Deletes the product with the given id.
     *
     * @throws ProductHasStockHistoryException if movements exist, because the
     *         ledger is an audit trail and must not be silently discarded
     */
    @Transactional
    public void deleteById(Long id) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        if (movementRepository.existsByProductId(id)) {
            throw new ProductHasStockHistoryException(id);
        }
        repository.delete(product);
        log.info("Deleted product id={} name='{}'", id, product.getName());
    }

    private String normalizeName(String name) {
        if (name == null) {
            throw new InvalidProductException("name must not be null");
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidProductException("name must not be blank");
        }
        return trimmed;
    }

    private String nameKey(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private String normalizeActor(String actor) {
        String value = actor == null ? "" : actor.trim();
        if (value.isEmpty()) {
            return "system";
        }
        if (value.length() > 100) {
            throw new InvalidProductException("actor must be at most 100 characters");
        }
        return value;
    }

    private String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null) {
            return null;
        }
        String value = idempotencyKey.trim();
        if (value.isEmpty()) {
            return null;
        }
        if (value.length() > 100) {
            throw new InvalidProductException("idempotency key must be at most 100 characters");
        }
        return value;
    }

    /**
     * Escapes the characters that have special meaning in a SQL LIKE pattern.
     * The repository query uses {@code !} as its escape character.
     */
    private String escapeLike(String value) {
        return value
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }
}
