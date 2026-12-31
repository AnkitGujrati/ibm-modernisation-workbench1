package com.workbench.attendance.service;

import java.util.List;

/**
 * The leave and work-from-home days of everybody, without layout.
 *
 * @param fromMonth yyyymm, for the heading
 * @param toMonth yyyymm, for the heading
 */
public record AttendanceReport(
        int fromMonth, int toMonth, List<AttendanceReportLine> lines, AttendanceReportTotals totals) {
    public AttendanceReport {
        lines = List.copyOf(lines);
    }
}
