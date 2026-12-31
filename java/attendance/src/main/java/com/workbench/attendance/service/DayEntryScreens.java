package com.workbench.attendance.service;

/** The entry screen. Whatever user interface is built later implements this. */
public interface DayEntryScreens {
    /**
     * Shows the entry screen and waits for the user.
     *
     * @param shown the values of the previous entry, which stay in the fields
     * @param result the result of the previous entry
     */
    Answer askEntry(DayEntryRequest shown, DayEntryResult result);

    /** @param request ignored for F3 */
    record Answer(ScreenKey key, DayEntryRequest request) {
    }
}
