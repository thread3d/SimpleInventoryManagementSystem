package com.store.inventory.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST endpoints for the inventory:
 *
 * <ul>
 *   <li>{@code POST /api/products}          - add a product</li>
 *   <li>{@code GET  /api/products}           - list products (paged)</li>
 *   <li>{@code GET  /api/products/{id}}      - get one product</li>
 *   <li>{@code PATCH /api/products/{id}}     - partially update a product</li>
 *   <li>{@code POST /api/products/{id}/archive} - retire a product</li>
 *   <li>{@code POST /api/products/{id}/unarchive} - restore a retired product</li>
 *   <li>{@code POST /api/products/{id}/stock} - adjust stock and record it</li>
 *   <li>{@code GET  /api/products/{id}/movements} - stock movement history</li>
 *   <li>{@code DELETE /api/products/{id}}    - remove a product</li>
 *   <li>{@code GET  /api/products/search}    - search by name</li>
 * </ul>
 */
@Validated
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    /**
     * Adds a new product to the inventory.
     */
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest request) {
        Product saved = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(ProductResponse.from(saved));
    }

    /**
     * Lists a page of products, ordered by name by default.
     */
    @GetMapping
    public Page<ProductResponse> list(
            @PageableDefault(size = 50, sort = "name", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return service.findAll(pageable).map(ProductResponse::from);
    }

    /**
     * Returns a single product by id.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> get(@PathVariable @Positive Long id) {
        Product product = service.findById(id);
        return ResponseEntity.ok()
                .eTag(entityTag(product))
                .body(ProductResponse.from(product));
    }

    /**
     * Partially updates an existing product. Fields left null in the payload
     * are preserved, so {@code {"quantity": 42}} changes only the quantity.
     */
    @PatchMapping("/{id}")
    public ResponseEntity<ProductResponse> update(
            @PathVariable @Positive Long id,
            @Valid @RequestBody ProductUpdateRequest update,
            @RequestHeader(value = HttpHeaders.IF_MATCH, required = false) String ifMatch) {
        Long expectedVersion = parseIfMatch(ifMatch);
        Product updated = service.update(id, update, expectedVersion);
        return ResponseEntity.ok()
                .eTag(entityTag(updated))
                .body(ProductResponse.from(updated));
    }

    /**
     * Archives (retires) a product. It disappears from list/search results but
     * remains retrievable by id and keeps its stock history.
     */
    @PostMapping("/{id}/archive")
    public ProductResponse archive(@PathVariable @Positive Long id) {
        return ProductResponse.from(service.archive(id));
    }

    /**
     * Restores an archived product to the active catalogue.
     */
    @PostMapping("/{id}/unarchive")
    public ProductResponse unarchive(@PathVariable @Positive Long id) {
        return ProductResponse.from(service.unarchive(id));
    }

    /**
     * Applies a stock adjustment (positive delta adds, negative delta removes)
     * and appends the adjustment to the product's movement history.
     */
    @PostMapping("/{id}/stock")
    public ProductResponse adjustStock(@PathVariable @Positive Long id,
                                       @Valid @RequestBody StockAdjustmentRequest request,
                                       Authentication authentication) {
        String actor = authentication == null ? "system" : authentication.getName();
        return ProductResponse.from(service.adjustStock(id, request, actor));
    }

    /**
     * Lists the stock movements for a product, newest first.
     */
    @GetMapping("/{id}/movements")
    public Page<StockMovementResponse> movements(
            @PathVariable @Positive Long id,
            @PageableDefault(size = 20) Pageable pageable) {
        return service.findMovements(id, pageable).map(StockMovementResponse::from);
    }

    /**
     * Removes a product from the inventory.
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive Long id) {
        service.deleteById(id);
    }

    /**
     * Searches for products by name. A blank query returns all products. The
     * result is paged and ordered by name by default.
     */
    @GetMapping("/search")
    public Page<ProductResponse> search(
            @RequestParam(name = "name", required = false) String name,
            @PageableDefault(size = 50, sort = "name", direction = Sort.Direction.ASC)
            Pageable pageable) {
        return service.search(name, pageable).map(ProductResponse::from);
    }

    private static String entityTag(Product product) {
        return "\"" + product.getVersion() + "\"";
    }

    private static Long parseIfMatch(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank() || "*".equals(ifMatch.trim())) {
            return null;
        }
        String value = ifMatch.trim();
        if (value.startsWith("W/")) {
            value = value.substring(2);
        }
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            throw new InvalidProductException("Invalid If-Match header");
        }
    }
}
