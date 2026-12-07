package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTest {

    @ParameterizedTest
    @CsvSource({
            "5,  '0,05 €'",
            "130, '1,30 €'",
            "2133, '21,33 €'",
            "-180, '-1,80 €'"
    })
    void shouldFormatCentsAsEuros(int cents, String expected) {
        assertThat(Money.format(cents)).isEqualTo(expected);
    }
}
