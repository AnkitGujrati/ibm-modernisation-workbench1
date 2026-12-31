package com.workbench.attendance.service;

/** The last line of the report. */
public record AttendanceReportTotals(int people, int leave, int workFromHome) {
    static final AttendanceReportTotals ZERO = new AttendanceReportTotals(0, 0, 0);

    /** The totals have five digits. */
    private static final int CAPACITY = 100_000;

    /** ATTRPT-R04: adds one person. A total above 99,999 LOSES ITS HIGH DIGIT, without an error. */
    AttendanceReportTotals plusLosingHighDigits(DayCounts days) {
        return new AttendanceReportTotals((people + 1) % CAPACITY, (leave + days.leave()) % CAPACITY,
                (workFromHome + days.workFromHome()) % CAPACITY);
    }
}
