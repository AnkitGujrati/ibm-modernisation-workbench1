package com.workbench.attendance.service;

import com.workbench.attendance.model.DayCount;

/**
 * The days of one person in one month.
 *
 * @param month as yyyymm
 */
public record MonthLine(int month, DayCount days) {
}
