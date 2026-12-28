package com.workbench.attendance.model;

import java.util.Comparator;

/**
 * The key of ATDAY. Days are ordered by employee, then by date.
 *
 * @param date a yyyymmdd number
 */
public record AttendanceDayKey(int employeeNumber, int date) implements Comparable<AttendanceDayKey> {
    private static final Comparator<AttendanceDayKey> ORDER =
            Comparator.comparingInt(AttendanceDayKey::employeeNumber).thenComparingInt(AttendanceDayKey::date);

    @Override
    public int compareTo(AttendanceDayKey other) {
        return ORDER.compare(this, other);
    }
}
