package com.workbench.attendance.service;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.FieldLimits;
import com.workbench.attendance.repository.AttendanceDayRepository;
import java.util.List;

public class DayCountService implements DayCounter {
    /** Higher than any day of a month, so that the whole last month is included. */
    private static final int END_OF_MONTH = 99;

    private final AttendanceDayRepository days;

    public DayCountService(AttendanceDayRepository days) {
        this.days = days;
    }

    @Override
    public DayCounts count(int employeeNumber, int fromMonth, int toMonth) {
        FieldLimits.number(employeeNumber, 7, "PEMP");
        // ATTCNT-R01: from the first to the last month, both included.
        int firstDate = FieldLimits.number(fromMonth, 6, "PFROM") * 100;
        int lastDate = FieldLimits.number(toMonth, 6, "PTO") * 100 + END_OF_MONTH;
        // ATTCNT-R02: only this person; the people list is not consulted.
        List<AttendanceDay> found = days.findByEmployee(employeeNumber, firstDate, lastDate);
        // ATTCNT-R03, ATTCNT-R04: each record is one full day, also on a weekend.
        // ATTCNT-R05: a record of any other type is in neither count.
        int leave = (int) found.stream().filter(AttendanceDay::isLeave).count();
        int workFromHome = (int) found.stream().filter(AttendanceDay::isWorkFromHome).count();
        // ATTCNT-R06: nothing is kept between calls.
        return new DayCounts(leave, workFromHome);
    }
}
