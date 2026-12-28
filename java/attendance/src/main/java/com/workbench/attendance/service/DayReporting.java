package com.workbench.attendance.service;

/** Prints the days of everyone, with their months and the totals. Replaces RPG program ATTRPT. */
public interface DayReporting {
    /**
     * Changes no table, so it can be repeated at any time.
     *
     * @param fromMonth first month, as yyyymm; only its length is checked
     * @param toMonth last month, included, as yyyymm; only its length is checked
     */
    DayReport run(int fromMonth, int toMonth);
}
