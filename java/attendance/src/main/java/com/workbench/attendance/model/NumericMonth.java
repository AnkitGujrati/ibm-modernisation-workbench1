package com.workbench.attendance.model;

import java.time.YearMonth;

/** Works with months stored as yyyymm numbers. */
public final class NumericMonth {
    private NumericMonth() {
    }

    public static int toNumber(YearMonth month) {
        return month.getYear() * 100 + month.getMonthValue();
    }

    /** @throws IllegalArgumentException if the number is not an existing month */
    public static YearMonth fromNumber(int yyyymm) {
        int year = yyyymm / 100;
        int month = yyyymm % 100;
        if (year < 1 || year > 9999 || month < 1 || month > 12) {
            throw new IllegalArgumentException(yyyymm + " is not a month in the form yyyymm");
        }
        return YearMonth.of(year, month);
    }

    /**
     * ATTINQ-R07, ATTRPT-R04 (changed): after month 12 comes month 01 of the next year, otherwise add 1.
     *
     * @param yyyymm need not be an existing month. The result can have 7 digits, which ends a loop up to 999999.
     */
    public static int next(int yyyymm) {
        return yyyymm % 100 == 12 ? yyyymm + 89 : yyyymm + 1;
    }
}
