package com.unittesting.parking.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CarParkTest {

    @Mock Barrier entryBarrier;
    @Mock Barrier exitBarrier;
    @Mock TicketPrinter printer;
    @Mock PaymentTerminal terminal;

    private static final ZoneId ZONE = ZoneOffset.UTC;

    private static class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override public ZoneId getZone() { return ZONE; }
        @Override public Instant instant() { return instant; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant, zone); }
    }

    private MutableClock clockAt(String iso) {
        return new MutableClock(Instant.parse(iso));
    }

    private CarPark park(int capacity, MutableClock clock) {
        return new CarPark(capacity, clock, new Tariff(), entryBarrier, exitBarrier, printer, terminal);
    }

    @Test
    void shouldRejectNonPositiveCapacity() {
        assertThatThrownBy(() -> park(0, clockAt("2026-11-12T10:00:00Z")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> park(-1, clockAt("2026-11-12T10:00:00Z")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldPrintAndOpenAtEntryThenGiveTheNextNumber() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(2, clock);

        Ticket first = park.enter().orElseThrow();
        clock.advance(Duration.ofMinutes(1));
        Ticket second = park.enter().orElseThrow();

        assertThat(first.number()).isEqualTo(1);
        assertThat(second.number()).isEqualTo(2);
        assertThat(park.freeSpaces()).isEqualTo(0);
        verify(entryBarrier, times(2)).open();
        verify(printer).print(first);
        verify(printer).print(second);
    }

    @Test
    void shouldKeepFullParkingBarrierClosedAndNotPrint() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(1, clock);

        assertThat(park.enter()).isPresent();
        assertThat(park.enter()).isEmpty();

        verify(entryBarrier).open();
        verify(printer, times(1)).print(any(Ticket.class));
        assertThat(park.freeSpaces()).isZero();
    }

    @Test
    void shouldNeverReuseTicketNumbersAfterASeatIsFreed() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(1, clock);
        Ticket first = park.enter().orElseThrow();

        assertThat(park.exit(first)).isTrue();
        Ticket second = park.enter().orElseThrow();

        assertThat(second.number()).isEqualTo(2);
    }

    @Test
    void shouldGiveZeroDuringTheFullPaidGracePeriodAndThenOnlyComplement() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);
        Ticket ticket = park.enter().orElseThrow();
        clock.advance(Duration.ofHours(2));
        when(terminal.charge(480)).thenReturn(true);

        assertThat(park.pay(ticket)).isTrue();
        clock.advance(Duration.ofMinutes(15));
        assertThat(park.amountDue(ticket)).isZero();

        clock.advance(Duration.ofSeconds(1));
        assertThat(park.amountDue(ticket)).isEqualTo(240);
    }

    @Test
    void shouldNotContactTerminalForFreeParking() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);
        Ticket ticket = park.enter().orElseThrow();
        clock.advance(Duration.ofMinutes(15));

        assertThat(park.pay(ticket)).isTrue();

        verifyNoInteractions(terminal);
        assertThat(ticket.isPaid()).isTrue();
        assertThat(ticket.amountPaid()).isZero();
    }

    @Test
    void shouldKeepTicketUnpaidWhenTerminalRefuses() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);
        Ticket ticket = park.enter().orElseThrow();
        clock.advance(Duration.ofMinutes(16));
        when(terminal.charge(240)).thenReturn(false);

        assertThat(park.pay(ticket)).isFalse();

        verify(terminal).charge(240);
        assertThat(ticket.isPaid()).isFalse();
    }

    @Test
    void shouldRecordAcceptedPaymentAmountAndTime() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);
        Ticket ticket = park.enter().orElseThrow();
        clock.advance(Duration.ofMinutes(16));
        when(terminal.charge(240)).thenReturn(true);

        assertThat(park.pay(ticket)).isTrue();

        assertThat(ticket.amountPaid()).isEqualTo(240);
        assertThat(ticket.paidAt()).isEqualTo(clock.instant().atZone(ZONE));
    }

    @Test
    void shouldRejectPaymentForAnAlreadyUsedTicket() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);
        Ticket ticket = park.enter().orElseThrow();

        assertThat(park.exit(ticket)).isTrue();
        assertThatThrownBy(() -> park.pay(ticket)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(terminal);
    }

    @Test
    void shouldReturnEmptyForRefusedLostTicketAndCharge2500WhenAccepted() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);

        when(terminal.charge(2500)).thenReturn(false);
        assertThat(park.lostTicket()).isEmpty();

        reset(terminal);
        when(terminal.charge(2500)).thenReturn(true);
        Ticket pass = park.lostTicket().orElseThrow();

        assertThat(pass.amountPaid()).isEqualTo(2500);
        verify(terminal).charge(2500);
        assertThat(park.exit(pass)).isTrue();
    }

    @Test
    void shouldExitOnlyOnceAndReleaseThePlace() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(1, clock);
        Ticket ticket = park.enter().orElseThrow();

        assertThat(park.exit(ticket)).isTrue();
        assertThat(park.freeSpaces()).isEqualTo(1);
        assertThat(park.exit(ticket)).isFalse();

        verify(exitBarrier, times(1)).open();
    }

    @Test
    void shouldKeepExitBarrierClosedWhileAmountIsDue() {
        MutableClock clock = clockAt("2026-11-12T10:00:00Z");
        CarPark park = park(10, clock);
        Ticket ticket = park.enter().orElseThrow();
        clock.advance(Duration.ofMinutes(16));

        assertThat(park.exit(ticket)).isFalse();

        verifyNoInteractions(exitBarrier);
        assertThat(park.freeSpaces()).isEqualTo(9);
    }
}
