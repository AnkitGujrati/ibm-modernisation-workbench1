package com.workbench.attsnd.model;

/**
 * A row of ATSENT: what HR was last told about one day (ATTSND-R15).
 *
 * @param type the type last sent, as in ATDAY
 * @param reason the reason last sent, as in ATDAY and not as written in the message
 * @param status S if HR has the day, X if it was cancelled; any other value counts as not sent (ATTSND-R07)
 * @param messageCount the number of messages about this day, also the last part of the message number (ATTSND-R12)
 * @param lastSent the job date of the last message. Only a number: rows that the RPG wrote can hold month, day, year,
 *     such as 12312026
 */
public record SentDay(int employeeNumber, int date, String type, String reason, String status, int messageCount,
        int lastSent) {
    private static final String SENT = "S";
    private static final String CANCELLED = "X";

    public SentDay {
        employeeNumber = FieldLimits.number(employeeNumber, 7, "ASEMPN");
        date = FieldLimits.number(date, 8, "ASDATE");
        type = FieldLimits.text(type, 1, "ASTYPE");
        reason = FieldLimits.text(reason, 30, "ASREAS");
        status = FieldLimits.text(status, 1, "ASSTAT");
        messageCount = FieldLimits.number(messageCount, 5, "ASCNT");
        lastSent = FieldLimits.number(lastSent, 8, "ASLAST");
    }

    /** ATTSND-R02: the starting point for a day that has no row yet. */
    public static SentDay neverSent(DayKey key) {
        return new SentDay(key.employeeNumber(), key.date(), "", "", "", 0, 0);
    }

    public DayKey key() {
        return new DayKey(employeeNumber, date);
    }

    public boolean isSent() {
        return status.equals(SENT);
    }

    /** ATTSND-R04: capitals and blanks in front count, blanks at the end do not. */
    public boolean hasContentOf(AttendanceDay day) {
        return type.equals(day.type()) && reason.equals(day.reason());
    }

    /** The row after one more message, about the day as it is now. ATTSND-R05: the count always continues. */
    public SentDay sentAs(AttendanceDay day, int jobDate) {
        return new SentDay(employeeNumber, date, day.type(), day.reason(), SENT,
                FiveDigitCounter.next(messageCount), jobDate);
    }

    /** The row after a cancellation. ATTSND-R06: type and reason stay as they were last sent. */
    public SentDay cancelled(int jobDate) {
        return new SentDay(employeeNumber, date, type, reason, CANCELLED, FiveDigitCounter.next(messageCount), jobDate);
    }
}
