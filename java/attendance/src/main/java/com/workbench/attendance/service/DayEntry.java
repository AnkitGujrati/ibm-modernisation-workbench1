package com.workbench.attendance.service;

/** Enters, changes or deletes the leave and work-from-home days of a person. Replaces RPG program ATTENT. */
public interface DayEntry {
    /** Handles one entry after another until the user presses F3. */
    void run(DayEntryScreen screen);

    /**
     * Checks one entry and saves or deletes all its days, or none.
     *
     * @throws com.workbench.attendance.repository.RepositoryException if saving failed for another reason than a day
     *         that someone else is using
     */
    DayEntryResult enter(DayEntryRequest request);
}
