package com.workbench.attsnd.model;

import java.util.Comparator;

/**
 * The unique key of ATDAY and ATSENT: by person, then by date.
 *
 * @param date the number yyyymmdd, which need not be an existing date (ATTSND-R16)
 */
public record DayKey(int employeeNumber, int date) implements Comparable<DayKey> {
    /** The lowest key that fits the columns. Reading on from here starts with the first row. */
    public static final DayKey START = new DayKey(-9_999_999, -99_999_999);

    private static final Comparator<DayKey> ORDER =
            Comparator.comparingInt(DayKey::employeeNumber).thenComparingInt(DayKey::date);

    @Override
    public int compareTo(DayKey other) {
        return ORDER.compare(this, other);
    }
}
