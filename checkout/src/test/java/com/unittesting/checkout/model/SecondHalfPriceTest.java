package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SecondHalfPriceTest {

    @ParameterizedTest
    @CsvSource({
            "1, 0",
            "2, 123",
            "3, 123",
            "4, 246"
    })
    void shouldDiscountTheSecondItemInEachCompletePairAndRoundUp(int quantity, int expectedDiscount) {
        Product item = new Product("item", "Article", 245, false);
        Promotion promotion = new SecondHalfPrice("item");
        Line line = new Line(item, quantity, 0);

        if (quantity == 1) {
            assertThat(promotion.apply(List.of(line), line.amount())).isEmpty();
        } else {
            assertThat(promotion.apply(List.of(line), line.amount()))
                    .hasValueSatisfying(discount -> assertThat(discount.amount()).isEqualTo(expectedDiscount));
        }
    }

    @Test
    void shouldNotApplyToWeightedProducts() {
        Product apples = new Product("apples", "Pommes", 199, true);
        Line line = new Line(apples, 3, 3000);

        assertThat(new SecondHalfPrice("apples").apply(List.of(line), line.amount())).isEmpty();
    }
}
