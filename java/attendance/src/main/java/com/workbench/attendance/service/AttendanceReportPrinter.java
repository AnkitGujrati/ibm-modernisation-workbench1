package com.workbench.attendance.service;

/**
 * Puts the report on paper, on a screen or in a file.
 *
 * <p>ATTRPT-R08 is NOT COMPLETE: nothing prints pages yet. The RPG repeats the heading, with a page number, before a
 * person or month line when the page is full, but not before the total line.
 *
 * <p>ATTRPT-R10 is NOT COMPLETE: the print layout is missing. Months must be shown as 2026-04, and counts without
 * leading zeros or thousands separator, with zero as 0. The report only supplies the numbers.
 */
public interface AttendanceReportPrinter {
    void print(AttendanceReport report);
}
