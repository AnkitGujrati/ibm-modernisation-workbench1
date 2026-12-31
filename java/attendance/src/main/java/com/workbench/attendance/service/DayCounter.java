package com.workbench.attendance.service;

/** Counts the leave and work-from-home days of one person between two months. Replaces RPG program ATTCNT. */
public interface DayCounter {
    /**
     * Returns zeros if nothing is found, also for an unknown person or when the first month is after the last.
     *
     * @param fromMonth first month as yyyymm; only its length is checked
     * @param toMonth last month as yyyymm, included; only its length is checked
     */
    DayCounts count(int employeeNumber, int fromMonth, int toMonth);
}
