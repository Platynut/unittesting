package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ProductTest {

    @Test
    void shouldRejectNullCode() {
        assertThatThrownBy(() -> new Product(null, "Lait", 100, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t", "\n"})
    void shouldRejectBlankCode(String code) {
        assertThatThrownBy(() -> new Product(code, "Lait", 100, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRejectNullName() {
        assertThatThrownBy(() -> new Product("milk", null, 100, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "\t", "\n"})
    void shouldRejectBlankName(String name) {
        assertThatThrownBy(() -> new Product("milk", name, 100, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void shouldRejectNonPositivePrice(int price) {
        assertThatThrownBy(() -> new Product("milk", "Lait", price, false))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
