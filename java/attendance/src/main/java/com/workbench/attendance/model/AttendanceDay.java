package com.workbench.attendance.model;

/**
 * A row of ATDAY: one whole day of leave or work from home.
 *
 * @param date the yyyymmdd number as stored. It is not a LocalDate, because days are counted by comparing plain
 *         numbers (ATTCNT-R01), and the table does not refuse a number that is not a date.
 * @param type {@link #LEAVE} or {@link #WORK_FROM_HOME}; another tool can have stored any other code
 */
public record AttendanceDay(int employeeNumber, int date, String type, String reason) {
    public static final String LEAVE = "L";
    public static final String WORK_FROM_HOME = "W";

    public AttendanceDay {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "ADEMPN");
        date = FieldLimits.number(date, 8, "ADDATE");
        type = FieldLimits.text(type, 1, "ADTYPE");
        reason = FieldLimits.text(reason, 30, "ADREAS");
    }

    public AttendanceDayKey key() {
        return new AttendanceDayKey(employeeNumber, date);
    }

    public boolean isLeave() {
        return type.equals(LEAVE);
    }

    public boolean isWorkFromHome() {
        return type.equals(WORK_FROM_HOME);
    }
}
