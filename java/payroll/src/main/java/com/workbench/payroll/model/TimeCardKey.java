package com.workbench.payroll.model;

import java.util.Comparator;

/** The key of TIMECARD. Cards are ordered by week, then by employee. */
public record TimeCardKey(int week, int employeeNumber) implements Comparable<TimeCardKey> {
    private static final Comparator<TimeCardKey> ORDER =
            Comparator.comparingInt(TimeCardKey::week).thenComparingInt(TimeCardKey::employeeNumber);

    @Override
    public int compareTo(TimeCardKey other) {
        return ORDER.compare(this, other);
    }
}
