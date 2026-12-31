package com.workbench.attsnd.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Dates as the numbers that the tables hold. The other direction is not needed: a stored number stays a number. */
public final class NumericDate {
    private NumericDate() {
    }

    /** Returns yyyymmdd. */
    public static int of(LocalDate date) {
        return date.getYear() * 10_000 + date.getMonthValue() * 100 + date.getDayOfMonth();
    }

    /** Returns yyyymmddhhmmss. */
    public static long of(LocalDateTime moment) {
        return of(moment.toLocalDate()) * 1_000_000L
                + moment.getHour() * 10_000 + moment.getMinute() * 100 + moment.getSecond();
    }
}
