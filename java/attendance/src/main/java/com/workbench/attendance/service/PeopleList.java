package com.workbench.attendance.service;

import java.util.List;

/**
 * The list screen of the inquiry.
 *
 * @param fromMonth the first month in use, as yyyymm; the same for toMonth
 * @param message the text for the user, or empty
 */
public record PeopleList(int fromMonth, int toMonth, List<PersonLine> lines, DayTotals totals, String message) {
    public PeopleList {
        lines = List.copyOf(lines);
    }
}
