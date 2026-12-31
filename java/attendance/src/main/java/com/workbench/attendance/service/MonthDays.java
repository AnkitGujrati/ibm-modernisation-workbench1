package com.workbench.attendance.service;

/**
 * The days of one person in one month.
 *
 * @param month yyyymm
 */
public record MonthDays(int month, DayCounts days) {
}
