package com.workbench.attendance.service;

import java.util.List;

/**
 * The leave and work-from-home report, without layout.
 *
 * @param fromMonth the first month in the heading, as yyyymm; the same for toMonth
 */
public record DayReport(int fromMonth, int toMonth, List<DayReportLine> lines, DayTotals totals) {
    public DayReport {
        lines = List.copyOf(lines);
    }

    /** ATTRPT-R05: everyone counts, also people without days. */
    public int numberOfPeople() {
        return lines.size();
    }
}
