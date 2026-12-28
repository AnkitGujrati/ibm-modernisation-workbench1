package com.workbench.attendance.service;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.FieldLimits;
import com.workbench.attendance.repository.AttendanceDayRepository;

public class DayCounterService implements DayCounter {
    private final AttendanceDayRepository days;

    public DayCounterService(AttendanceDayRepository days) {
        this.days = days;
    }

    @Override
    public DayCount count(int employeeNumber, int fromMonth, int toMonth) {
        FieldLimits.number(employeeNumber, 7, "PEMP");
        FieldLimits.number(fromMonth, 6, "PFROM");
        FieldLimits.number(toMonth, 6, "PTO");
        // ATTCNT-R01: day 00 and day 99 are plain outer limits, so a month that does not exist is no error.
        int firstDate = fromMonth * 100;
        int lastDate = toMonth * 100 + 99;
        // ATTCNT-R06: every count starts at zero.
        int leave = 0;
        int workFromHome = 0;
        // ATTCNT-R02: only this person and these months; weekends count too, and ATEMP is not looked at.
        for (AttendanceDay day : days.findBetween(employeeNumber, firstDate, lastDate)) {
            // ATTCNT-R05: any other code is left out without a message.
            if (day.isLeave()) {
                leave++; // ATTCNT-R03
            } else if (day.isWorkFromHome()) {
                workFromHome++; // ATTCNT-R04
            }
        }
        return new DayCount(leave, workFromHome);
    }
}
