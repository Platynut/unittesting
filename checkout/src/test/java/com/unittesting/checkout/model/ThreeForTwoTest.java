package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ThreeForTwoTest {

    @ParameterizedTest
    @CsvSource({
            "1, 0",
            "2, 0",
            "3, 100",
            "5, 100",
            "6, 200"
    })
    void shouldDiscountOneUnitForEachCompleteGroupOfThree(int quantity, int expectedDiscount) {
        Product item = new Product("item", "Article", 100, false);
        Promotion promotion = new ThreeForTwo("item");
        Line line = new Line(item, quantity, 0);

        if (expectedDiscount == 0) {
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

        assertThat(new ThreeForTwo("apples").apply(List.of(line), line.amount())).isEmpty();
    }
}
