package com.workbench.attendance.service;

/**
 * Puts the report on paper, on a screen or in a file.
 *
 * <p>ATTRPT-R06, ATTRPT-R07 and the page number of ATTRPT-R01 are NOT COMPLETE: nothing prints pages yet. An
 * implementation for paper must print the heading with a page number at the start, and again on a new page before a
 * person line or a month line when the page is full. The totals line follows without that check, so it stays on the
 * page that has just become full.
 */
public interface DayReportPrinter {
    void print(DayReport report);
}
