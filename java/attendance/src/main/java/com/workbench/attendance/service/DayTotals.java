package com.workbench.attendance.service;

import java.util.List;

/** ATTINQ-R05, ATTRPT-R05 (changed): the days of everyone listed. Not limited to 5 digits as in the RPG. */
public record DayTotals(long leave, long workFromHome) {

    static DayTotals of(List<PersonLine> lines) {
        return new DayTotals(
                lines.stream().mapToLong(line -> line.days().leave()).sum(),
                lines.stream().mapToLong(line -> line.days().workFromHome()).sum());
    }
}
