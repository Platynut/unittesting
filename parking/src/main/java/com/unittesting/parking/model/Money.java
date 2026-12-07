package com.unittesting.parking.model;

/** Formats an amount in cents: 960 -> "9,60 €", 100 -> "1,00 €". */
public final class Money {
    private Money() { }

    public static String format(int cents) {
        int euros = cents / 100;
        int remainder = Math.abs(cents % 100);
        return (cents < 0 ? "-" : "") + Math.abs(euros) + ","
                + String.format("%02d", remainder) + " €";
    }
}
