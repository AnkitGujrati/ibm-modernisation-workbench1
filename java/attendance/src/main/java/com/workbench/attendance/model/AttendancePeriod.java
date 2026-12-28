package com.workbench.attendance.model;

import java.time.YearMonth;

/**
 * The months in which days can be entered, seen and printed. One setting for the whole set.
 *
 * <p>It may cross a year end.
 */
public record AttendancePeriod(YearMonth first, YearMonth last) {
    /** April to December 2026, the months that are fixed in the RPG. */
    public static final AttendancePeriod DEFAULT = ofMonths(202604, 202612);

    public AttendancePeriod {
        if (first.isAfter(last)) {
            throw new IllegalArgumentException("The period starts in " + first + ", after its last month " + last);
        }
    }

    /** @param firstMonth as yyyymm; the same for lastMonth */
    public static AttendancePeriod ofMonths(int firstMonth, int lastMonth) {
        return new AttendancePeriod(NumericMonth.fromNumber(firstMonth), NumericMonth.fromNumber(lastMonth));
    }

    /** As yyyymm. */
    public int firstMonth() {
        return NumericMonth.toNumber(first);
    }

    /** As yyyymm. */
    public int lastMonth() {
        return NumericMonth.toNumber(last);
    }

    /** The first day of the first month, as yyyymmdd. */
    public int firstDay() {
        return NumericDate.toNumber(first.atDay(1));
    }

    /** The last calendar day of the last month, as yyyymmdd. */
    public int lastDay() {
        return NumericDate.toNumber(last.atEndOfMonth());
    }
}
