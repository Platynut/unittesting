package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ThresholdDiscountTest {

    @ParameterizedTest
    @CsvSource({
            "4999, false",
            "5000, true",
            "5001, true"
    })
    void shouldApplyDiscountWhenSubtotalMeetsOrExceedsThreshold(int subtotal, boolean expected) {
        Promotion promotion = new ThresholdDiscount(5000, 500);

        assertThat(promotion.apply(List.of(), subtotal).isPresent()).isEqualTo(expected);
    }
}
