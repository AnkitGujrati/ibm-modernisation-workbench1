package com.workbench.attendance.service;

import java.time.LocalDate;

/** The only period the application covers: April to December 2026. */
final class AttendancePeriod {
    static final LocalDate FIRST_DAY = LocalDate.of(2026, 4, 1);
    static final LocalDate LAST_DAY = LocalDate.of(2026, 12, 31);
    /** yyyymm */
    static final int FIRST_MONTH = 202604;
    /** yyyymm */
    static final int LAST_MONTH = 202612;

    private AttendancePeriod() {
    }
}
