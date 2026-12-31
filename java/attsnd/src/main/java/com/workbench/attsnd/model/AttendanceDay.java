package com.workbench.attsnd.model;

/**
 * A row of ATDAY.
 *
 * @param date the number yyyymmdd, not checked to be an existing date (ATTSND-R16)
 * @param type normally L or W; any other value from outside is kept as it is
 */
public record AttendanceDay(int employeeNumber, int date, String type, String reason) {
    public AttendanceDay {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "ADEMPN");
        date = FieldLimits.number(date, 8, "ADDATE");
        type = FieldLimits.text(type, 1, "ADTYPE");
        reason = FieldLimits.text(reason, 30, "ADREAS");
    }

    public DayKey key() {
        return new DayKey(employeeNumber, date);
    }

    /** ATTSND-R11, changed: only capital L (leave) and W (work from home) are sent. */
    public boolean hasKnownType() {
        return type.equals("L") || type.equals("W");
    }
}
