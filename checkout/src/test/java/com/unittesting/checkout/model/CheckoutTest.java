package com.unittesting.checkout.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CheckoutTest {

    private static final Clock TODAY = Clock.fixed(
            Instant.parse("2026-11-12T12:00:00Z"), ZoneOffset.UTC);

    @Mock Catalogue catalogue;
    @Mock Scale scale;
    @Mock PaymentTerminal terminal;
    @Mock ReceiptPrinter printer;

    private Product milk;

    @BeforeEach
    void setUp() {
        milk = new Product("milk", "Lait", 100, false);
        lenient().when(catalogue.find("milk")).thenReturn(Optional.of(milk));
    }

    private Checkout checkout() {
        return new Checkout(catalogue, List.of(), scale, terminal, printer, TODAY);
    }

    private Checkout checkout(List<Promotion> promotions) {
        return new Checkout(catalogue, promotions, scale, terminal, printer, TODAY);
    }

    private void scanMilk(Checkout checkout, int quantity) {
        for (int i = 0; i < quantity; i++) {
            checkout.scan("milk");
        }
    }

    @Test
    void shouldApplyPromotionsUsingTheOriginalSubtotal() {
        Checkout checkout = checkout(List.of(
                new ThreeForTwo("milk"),
                new ThresholdDiscount(250, 50)));
        scanMilk(checkout, 3);

        assertThat(checkout.discounts()).extracting(Discount::amount)
                .containsExactly(100, 50);
    }

    @Test
    void shouldRejectUnknownBarcode() {
        when(catalogue.find("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> checkout().scan("unknown"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldCombineUnitsOfTheSameProductEvenWhenScansAreInterleaved() {
        Product yoghurt = new Product("yoghurt", "Yaourt", 50, false);
        when(catalogue.find("yoghurt")).thenReturn(Optional.of(yoghurt));
        Checkout checkout = checkout();

        checkout.scan("milk");
        checkout.scan("yoghurt");
        checkout.scan("milk");

        assertThat(checkout.lines()).hasSize(2);
        assertThat(checkout.lines())
                .extracting(line -> line.product().code() + ":" + line.quantity())
                .containsExactly("milk:2", "yoghurt:1");
    }

    @Test
    void shouldSubtractTrayWeightBeforeAddingWeightedProduct() {
        Product apples = new Product("apples", "Pommes", 199, true);
        when(catalogue.find("apples")).thenReturn(Optional.of(apples));
        when(scale.grams()).thenReturn(1270);
        Checkout checkout = checkout();

        checkout.scan("apples");

        assertThat(checkout.lines()).singleElement()
                .satisfies(line -> {
                    assertThat(line.grams()).isEqualTo(1250);
                    assertThat(line.amount()).isEqualTo(249);
                });
    }

    @ParameterizedTest
    @CsvSource({"20", "19"})
    void shouldRejectNonPositiveNetWeightWithoutAddingALine(int grossWeight) {
        Product apples = new Product("apples", "Pommes", 199, true);
        when(catalogue.find("apples")).thenReturn(Optional.of(apples));
        when(scale.grams()).thenReturn(grossWeight);
        Checkout checkout = checkout();

        assertThatThrownBy(() -> checkout.scan("apples"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(checkout.lines()).isEmpty();
    }

    @Test
    void shouldKeepEachWeighingOnItsOwnLineAndCancelTheLatestOne() {
        Product apples = new Product("apples", "Pommes", 199, true);
        when(catalogue.find("apples")).thenReturn(Optional.of(apples));
        when(scale.grams()).thenReturn(1200, 1300);
        Checkout checkout = checkout();

        checkout.scan("apples");
        checkout.scan("apples");
        assertThat(checkout.lines()).hasSize(2);
        assertThat(checkout.lines()).extracting(Line::grams).containsExactly(1180, 1280);

        checkout.cancel("apples");

        assertThat(checkout.lines()).singleElement()
                .extracting(Line::grams).isEqualTo(1180);
    }

    @Test
    void shouldCancelOneUnitAndRemoveAnEmptyLine() {
        Checkout checkout = checkout();
        scanMilk(checkout, 2);

        checkout.cancel("milk");
        assertThat(checkout.lines()).singleElement()
                .extracting(Line::quantity).isEqualTo(1);

        checkout.cancel("milk");
        assertThat(checkout.lines()).isEmpty();
    }

    @Test
    void shouldRejectCancellationOfProductNotInBasket() {
        assertThatThrownBy(() -> checkout().cancel("milk"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldAcceptCouponOnExpiryDateAtMinimumAndRejectSameCodeTwice() {
        Product tenEuroItem = new Product("ten", "Article", 1000, false);
        when(catalogue.find("ten")).thenReturn(Optional.of(tenEuroItem));
        Checkout checkout = checkout();
        checkout.scan("ten");
        Coupon validToday = new Coupon("TODAY", 100, 1000, LocalDate.now(TODAY));

        assertThat(checkout.applyCoupon(validToday)).isTrue();
        assertThat(checkout.applyCoupon(new Coupon(
                "TODAY", 100, 1000, LocalDate.now(TODAY)))).isFalse();
    }

    @Test
    void shouldRejectExpiredCouponOrCouponAboveSubtotal() {
        Checkout checkout = checkout();
        scanMilk(checkout, 1);

        assertThat(checkout.applyCoupon(new Coupon(
                "OLD", 10, 0, LocalDate.now(TODAY).minusDays(1)))).isFalse();
        assertThat(checkout.applyCoupon(new Coupon(
                "MINIMUM", 10, 101, LocalDate.now(TODAY)))).isFalse();
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "1, 1",
            "100, 1",
            "101, 2",
            "365, 4"
    })
    void shouldEarnOnePointPerStartedEuro(int amount, int expectedPoints) {
        Checkout checkout = checkout();
        if (amount > 0) {
            Product item = new Product("points", "Article", amount, false);
            when(catalogue.find("points")).thenReturn(Optional.of(item));
            checkout.scan("points");
        }

        assertThat(checkout.pointsEarned()).isEqualTo(expectedPoints);
    }

    @Test
    void shouldNeverReturnNegativeTotalWhenDiscountsExceedSubtotal() {
        Checkout checkout = checkout();
        scanMilk(checkout, 1);
        assertThat(checkout.applyCoupon(new Coupon(
                "LARGE", 500, 100, LocalDate.now(TODAY)))).isTrue();

        assertThat(checkout.total()).isZero();
    }

    @Test
    void shouldChargeDiscountedTotalAndDoNothingElseWhenPaymentIsRefused() {
        Checkout checkout = checkout();
        checkout.scanLoyaltyCard(7);
        scanMilk(checkout, 2);
        assertThat(checkout.applyCoupon(new Coupon(
                "DISCOUNT", 101, 200, LocalDate.now(TODAY)))).isTrue();
        when(terminal.charge(99)).thenReturn(false);

        assertThat(checkout.pay()).isFalse();

        verify(terminal).charge(99);
        verifyNoInteractions(printer);
        assertThat(checkout.loyaltyPoints()).isEqualTo(7);
        assertThat(checkout.isPaid()).isFalse();
        checkout.scan("milk");
    }

    @Test
    void shouldRejectEmptyBasketWithoutContactingPaymentTerminal() {
        Checkout checkout = checkout();

        assertThatThrownBy(checkout::pay).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(terminal, printer);
    }

    @Test
    void shouldPrintReceiptCreditPointsAndCloseCheckoutAfterAcceptedPayment() {
        Checkout checkout = checkout();
        checkout.scanLoyaltyCard(7);
        scanMilk(checkout, 2);
        assertThat(checkout.applyCoupon(new Coupon(
                "DISCOUNT", 101, 200, LocalDate.now(TODAY)))).isTrue();
        when(terminal.charge(99)).thenReturn(true);

        assertThat(checkout.pay()).isTrue();

        ArgumentCaptor<Receipt> receipt = ArgumentCaptor.forClass(Receipt.class);
        verify(printer).print(receipt.capture());
        assertThat(receipt.getValue().total()).isEqualTo(99);
        assertThat(receipt.getValue().pointsEarned()).isEqualTo(1);
        verify(terminal).charge(99);
        assertThat(checkout.loyaltyPoints()).isEqualTo(8);
        assertThat(checkout.isPaid()).isTrue();
        assertThatThrownBy(() -> checkout.scan("milk")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> checkout.cancel("milk")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> checkout.applyCoupon(
                new Coupon("CLOSED", 10, 0, LocalDate.now(TODAY))))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(checkout::pay).isInstanceOf(IllegalStateException.class);
    }
}
