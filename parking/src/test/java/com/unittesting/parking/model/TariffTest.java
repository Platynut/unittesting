package com.unittesting.parking.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TariffTest {

    private final Tariff tariff = new Tariff();

    @ParameterizedTest
    @CsvSource({
            "2026-11-12T10:00:00, 2026-11-12T10:14:59, 0",
            "2026-11-12T10:00:00, 2026-11-12T10:15:00, 0",
            "2026-11-12T10:00:00, 2026-11-12T10:16:00, 240",
            "2026-11-12T10:00:00, 2026-11-12T11:00:00, 240",
            "2026-11-12T10:00:00, 2026-11-12T11:00:01, 480",
            "2026-11-12T19:30:00, 2026-11-12T21:30:00, 340",
            "2026-11-12T20:00:00, 2026-11-12T21:00:00, 100",
            "2026-11-12T08:00:00, 2026-11-12T09:00:00, 240",
            "2026-11-12T10:00:00, 2026-11-13T10:00:00, 1800",
            "2026-11-12T10:00:00, 2026-11-14T10:00:00, 3600",
            "2026-11-12T10:00:00, 2026-11-14T10:30:00, 3840"
    })
    void shouldCalculateThePrice(String entryText, String exitText, int expected) {
        ZonedDateTime entry = LocalDateTime.parse(entryText).atZone(ZoneId.of("Europe/Paris"));
        ZonedDateTime exit = LocalDateTime.parse(exitText).atZone(ZoneId.of("Europe/Paris"));

        assertThat(tariff.price(entry, exit)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "2026-03-29T01:30:00, 2026-03-29T03:30:00, 100",
            "2026-10-25T01:30:00, 2026-10-25T03:30:00, 300"
    })
    void shouldUseElapsedTimeAcrossClockChanges(String entryText, String exitText, int expected) {
        ZonedDateTime entry = LocalDateTime.parse(entryText).atZone(ZoneId.of("Europe/Paris"));
        ZonedDateTime exit = LocalDateTime.parse(exitText).atZone(ZoneId.of("Europe/Paris"));

        assertThat(tariff.price(entry, exit)).isEqualTo(expected);
    }
}
