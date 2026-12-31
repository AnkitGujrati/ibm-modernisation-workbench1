package com.workbench.attendance.service;

import com.workbench.attendance.model.Person;
import java.util.List;

/**
 * A person on the report.
 *
 * @param days the days of the whole period
 * @param months only the months with days; counted separately, so they can differ from days if someone enters days
 *     in between
 */
public record AttendanceReportLine(Person person, DayCounts days, List<MonthDays> months) {
    public AttendanceReportLine {
        months = List.copyOf(months);
    }
}
