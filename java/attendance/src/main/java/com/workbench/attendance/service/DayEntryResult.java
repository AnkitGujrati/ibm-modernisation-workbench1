package com.workbench.attendance.service;

/**
 * What the user sees after an entry.
 *
 * @param employeeName empty if the person was not found
 * @param message the first mistake, or how many days were saved or deleted
 */
public record DayEntryResult(String employeeName, String message) {
    static final DayEntryResult NONE = new DayEntryResult("", "");
}
