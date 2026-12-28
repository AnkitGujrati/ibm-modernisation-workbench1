package com.workbench.payroll.model;

import java.time.DateTimeException;
import java.time.LocalDate;

/** Converts between dates and the yyyymmdd numbers in which the ledger stores them. */
public final class NumericDate {
    private NumericDate() {
    }

    public static int toNumber(LocalDate date) {
        return date.getYear() * 10_000 + date.getMonthValue() * 100 + date.getDayOfMonth();
    }

    /** @throws IllegalArgumentException if the number is not an existing date */
    public static LocalDate fromNumber(int yyyymmdd) {
        try {
            return LocalDate.of(yyyymmdd / 10_000, yyyymmdd / 100 % 100, yyyymmdd % 100);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException(yyyymmdd + " is not a date in the form yyyymmdd", e);
        }
    }
}
