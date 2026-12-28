package com.workbench.attendance.service;

import com.workbench.attendance.model.DayCount;

/** Counts the leave and work-from-home days of one person between two months. Replaces RPG program ATTCNT. */
public interface DayCounter {
    /**
     * @param employeeNumber an unknown person has 0 days
     * @param fromMonth first month, as yyyymm; only its length is checked
     * @param toMonth last month, included, as yyyymm; only its length is checked
     */
    DayCount count(int employeeNumber, int fromMonth, int toMonth);
}
