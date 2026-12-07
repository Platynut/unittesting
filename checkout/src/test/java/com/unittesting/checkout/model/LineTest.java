package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LineTest {

    @ParameterizedTest
    @CsvSource({
            "199, 1248, 248",
            "199, 1250, 249"
    })
    void shouldRoundWeightedItemAmountToNearestCent(int pricePerKg, int grams, int expected) {
        Product fruit = new Product("fruit", "Fruit", pricePerKg, true);

        assertThat(new Line(fruit, 1, grams).amount()).isEqualTo(expected);
    }
}
