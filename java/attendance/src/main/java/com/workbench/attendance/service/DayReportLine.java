package com.workbench.attendance.service;

import java.util.List;

/**
 * One person on the report.
 *
 * @param months only the months in which the person had days
 */
public record DayReportLine(PersonLine person, List<MonthLine> months) {
    public DayReportLine {
        months = List.copyOf(months);
    }
}
