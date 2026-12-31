package com.workbench.attendance.service;

/** Prints the days of every person, with their months. Replaces RPG program ATTRPT. */
public interface AttendanceReporter {
    /**
     * Changes nothing in the tables.
     *
     * @param fromMonth first month as yyyymm; only its length is checked
     * @param toMonth last month as yyyymm, included; only its length is checked
     */
    AttendanceReport run(int fromMonth, int toMonth);
}
