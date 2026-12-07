package com.unittesting.parking.model;

import java.time.Duration;
import java.time.ZonedDateTime;

/**
 * The fares.
 * <ul>
 *   <li>A stay of 15 minutes or less is free.</li>
 *   <li>Otherwise every started hour is charged: 2,40 € by day, 1,00 € by night (20:00 to 07:59).
 *       The rate of an hour is the one in force when that hour starts.</li>
 *   <li>Each started period of 24 hours (counted from the entry) costs at most 18,00 €.</li>
 * </ul>
 */
public class Tariff {

    public static final Duration FREE = Duration.ofMinutes(15);
    public static final int DAY_RATE = 240;
    public static final int NIGHT_RATE = 100;
    public static final int NIGHT_START = 20;
    public static final int NIGHT_END = 8;
    public static final int DAILY_CAP = 1800;
    public static final int LOST_TICKET = 2500;

    public int price(ZonedDateTime entry, ZonedDateTime exit) {
        Duration stay = Duration.between(entry, exit);
        if (stay.isNegative() || stay.compareTo(FREE) <= 0) {
            return 0;
        }

        long remainingSeconds = stay.toSeconds();
        int total = 0;
        long periodStart = 0;

        while (remainingSeconds > 0) {
            long periodSeconds = Math.min(remainingSeconds, Duration.ofDays(1).toSeconds());
            int hours = (int) ((periodSeconds + 3599) / 3600);
            int periodCost = 0;

            for (int k = 0; k < hours; k++) {
                long elapsedSeconds = (periodStart + k) * 3600;
                ZonedDateTime hourStart = entry.toInstant().plusSeconds(elapsedSeconds)
                        .atZone(entry.getZone());
                periodCost += rateAt(hourStart);
            }

            total += Math.min(periodCost, DAILY_CAP);
            remainingSeconds -= periodSeconds;
            periodStart += 24;
        }
        return total;
    }

    /** The hourly rate in force at this moment. */
    public int rateAt(ZonedDateTime moment) {
        int hour = moment.getHour();
        boolean night = hour >= NIGHT_START || hour < NIGHT_END;
        return night ? NIGHT_RATE : DAY_RATE;
    }
}
