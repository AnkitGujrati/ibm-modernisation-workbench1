package com.workbench.attendance.model;

/**
 * A row of ATDAY.
 *
 * @param date the number yyyymmdd. It is not a LocalDate, because the table accepts any number and a row from
 *     outside this application is counted by its number, even if that is no existing date (ATTCNT-R01)
 * @param type normally L or W; any other value from outside is kept as it is (ATTCNT-R05)
 */
public record AttendanceDay(int employeeNumber, int date, String type, String reason) {
    private static final String LEAVE = "L";
    private static final String WORK_FROM_HOME = "W";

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
