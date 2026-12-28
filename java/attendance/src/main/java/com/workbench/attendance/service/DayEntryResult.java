package com.workbench.attendance.service;

/**
 * What the entry screen shows next.
 *
 * @param fields the values to show in the input fields; the type is empty after a successful save or delete
 * @param personName the name for the number in the fields, or empty if that person is not on the attendance list
 * @param message the text for the user, or empty
 */
public record DayEntryResult(DayEntryRequest fields, String personName, String message) {
    /** The screen before anything is typed. */
    public static final DayEntryResult START = new DayEntryResult(DayEntryRequest.EMPTY, "", "");
}
