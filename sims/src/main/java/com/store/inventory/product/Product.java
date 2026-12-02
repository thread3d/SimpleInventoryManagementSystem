package com.store.inventory.product;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * A product stored in the inventory.
 *
 * <p>Instances are persisted as JPA entities. All fields are mutable through
 * setters because JPA and the service layer need to apply partial updates, but
 * setters enforce the business invariants: a non-blank name of at most 120
 * characters, a description of at most 500 characters, a positive price and a
 * non-negative quantity. This means an invalid product cannot be persisted
 * through the normal application path. Names are additionally stored with a
 * normalized key used for case-insensitive uniqueness.</p>
 */
@Entity
@Table(name = "products",
        uniqueConstraints = @UniqueConstraint(name = "uk_products_name_key", columnNames = "name_key"))
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    /**
     * Normalized (trimmed, lower-cased) form of {@link #name}. A database
     * unique index on this column makes case-insensitive name uniqueness hold
     * even when two requests race past the service-level check.
     */
    @Column(name = "name_key", nullable = false, length = 255)
    private String nameKey;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "price", nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "quantity", nullable = false)
    private int quantity;

    /**
     * Optimistic-locking version. Hibernate increments this on every update,
     * so two concurrent updates cannot silently overwrite each other.
     */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Archived products are retired: they remain addressable by id (and keep
     * their stock history) but are hidden from list and search results.
     */
    @Column(name = "archived", nullable = false)
    private boolean archived;

    /**
     * Creates a product that is not yet persisted.
     *
     * @param name         product name, must not be blank
     * @param description  free-text description, may be blank
     * @param price        unit price, must be positive
     * @param quantity     number of units on hand, must not be negative
     */
    public Product(String name, String description, BigDecimal price, int quantity) {
        setName(name);
        setDescription(description);
        setPrice(price);
        setQuantity(quantity);
    }

    /** JPA no-arg constructor. */
    protected Product() {
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /**
     * The normalized key used for case-insensitive uniqueness. It is derived
     * from the name and is not part of the public API.
     */
    public String getNameKey() {
        return nameKey;
    }

    public void setName(String name) {
        if (name == null) {
            throw new InvalidProductException("name must not be null");
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidProductException("name must not be blank");
        }
        if (trimmed.length() > 120) {
            throw new InvalidProductException("name must be at most 120 characters");
        }
        this.name = trimmed;
        this.nameKey = trimmed.toLowerCase(Locale.ROOT);
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        String value = description == null ? "" : description.trim();
        if (value.length() > 500) {
            throw new InvalidProductException("description must be at most 500 characters");
        }
        this.description = value;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        if (price == null) {
            throw new InvalidProductException("price must be supplied");
        }
        // Validate the value that will actually be stored. Checking before
        // rounding would allow e.g. 0.004 to become 0.00 in the database.
        BigDecimal rounded = price.setScale(2, RoundingMode.HALF_UP);
        if (rounded.signum() <= 0) {
            throw new InvalidProductException("price must be positive");
        }
        this.price = rounded;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity < 0) {
            throw new InvalidProductException("quantity must not be negative");
        }
        this.quantity = quantity;
    }

    public long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }

    /**
     * Equality is based on the database identifier. Two distinct transient
     * products are never equal, and a product's hash changes once it is
     * persisted; do not place unsaved products in hash-based collections.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Product other)) {
            return false;
        }
        Long thisId = getId();
        Long otherId = other.getId();
        return thisId != null && thisId.equals(otherId);
    }

    @Override
    public int hashCode() {
        Long id = getId();
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "Product{id=" + id + ", name='" + name + "', description='" + description +
                "', price=" + price + ", quantity=" + quantity + ", version=" + version + '}';
    }
}
