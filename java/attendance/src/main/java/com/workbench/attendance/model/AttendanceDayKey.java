package com.workbench.attendance.model;

import java.util.Comparator;

/** The unique key of ATDAY: by person, then by date. */
public record AttendanceDayKey(int employeeNumber, int date) implements Comparable<AttendanceDayKey> {
    private static final Comparator<AttendanceDayKey> ORDER =
            Comparator.comparingInt(AttendanceDayKey::employeeNumber).thenComparingInt(AttendanceDayKey::date);

    @Override
    public int compareTo(AttendanceDayKey other) {
        return ORDER.compare(this, other);
    }
}
