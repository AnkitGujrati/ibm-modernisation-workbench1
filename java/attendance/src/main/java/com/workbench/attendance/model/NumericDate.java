package com.workbench.attendance.model;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Optional;

/** Converts between dates and the yyyymmdd numbers of the screen and of ATDAY. */
public final class NumericDate {
    private NumericDate() {
    }

    public static int toNumber(LocalDate date) {
        return date.getYear() * 10_000 + date.getMonthValue() * 100 + date.getDayOfMonth();
    }

    /** Returns the date, or empty if the number is not an existing date. RPG dates start in the year 1. */
    public static Optional<LocalDate> fromNumber(int yyyymmdd) {
        int year = yyyymmdd / 10_000;
        if (year < 1) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.of(year, yyyymmdd / 100 % 100, yyyymmdd % 100));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }
}
