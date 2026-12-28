package com.workbench.attendance.service;

import java.util.Optional;

/** The entry screen. Whatever user interface is built later implements this. */
public interface DayEntryScreen {
    /** Shows the result of the previous entry and returns the next one, or empty when the user presses F3. */
    Optional<DayEntryRequest> askDays(DayEntryResult previous);
}
