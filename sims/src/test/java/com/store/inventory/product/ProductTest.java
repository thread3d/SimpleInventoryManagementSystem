package com.store.inventory.product;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductTest {

    private final Product product = new Product("Widget", "A basic widget", new BigDecimal("9.99"), 10);

    @Test
    void exposesItsDetails() {
        assertThat(product.getName()).isEqualTo("Widget");
        assertThat(product.getDescription()).isEqualTo("A basic widget");
        assertThat(product.getPrice()).isEqualByComparingTo("9.99");
        assertThat(product.getQuantity()).isEqualTo(10);
        assertThat(product.getVersion()).isZero();
    }

    @Test
    void trimsNameAndDescription() {
        Product trimmed = new Product("  Widget  ", "  A widget  ", new BigDecimal("9.99"), 1);

        assertThat(trimmed.getName()).isEqualTo("Widget");
        assertThat(trimmed.getDescription()).isEqualTo("A widget");
    }

    @Test
    void derivesCaseInsensitiveNameKey() {
        Product product = new Product("  Widget  ", "", new BigDecimal("9.99"), 1);

        assertThat(product.getNameKey()).isEqualTo("widget");

        product.setName("WIDGET");
        assertThat(product.getName()).isEqualTo("WIDGET");
        assertThat(product.getNameKey()).isEqualTo("widget");
    }

    @Test
    void roundsPriceToTwoDecimals() {
        Product priced = new Product("Rounded", "", new BigDecimal("1.005"), 1);

        assertThat(priced.getPrice()).isEqualByComparingTo("1.01");
    }

    @Test
    void rejectsPriceThatRoundsToZero() {
        assertThatThrownBy(() -> new Product("Bad", "", new BigDecimal("0.004"), 1))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("price");
    }

    @Test
    void rejectsBlankName() {
        assertThatThrownBy(() -> new Product("   ", "", new BigDecimal("1.00"), 1))
                .isInstanceOf(InvalidProductException.class)
                .hasMessageContaining("name");
    }

    @Test
    void rejectsNullName() {
        assertThatThrownBy(() -> new Product(null, "", new BigDecimal("1.00"), 1))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void rejectsOverlongName() {
        assertThatThrownBy(() -> new Product("x".repeat(121), "", new BigDecimal("1.00"), 1))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void rejectsNonPositivePrice() {
        assertThatThrownBy(() -> new Product("Bad", "", new BigDecimal("0.00"), 1))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void rejectsMissingPrice() {
        assertThatThrownBy(() -> new Product("Bad", "", null, 1))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void rejectsNegativeQuantity() {
        assertThatThrownBy(() -> new Product("Bad", "", new BigDecimal("1.00"), -1))
                .isInstanceOf(InvalidProductException.class);
    }

    @Test
    void transientProductsAreOnlyEqualToThemselves() {
        Product other = new Product("Widget", "A basic widget", new BigDecimal("9.99"), 10);

        assertThat(product).isEqualTo(product);
        assertThat(product).isNotEqualTo(other);
    }
}
