package com.workbench.attendance.service;

/** Enters, changes or deletes leave and work-from-home days of a person. Replaces RPG program ATTENT. */
public interface DayEntry {
    /** Handles one entry after another until the user presses F3. */
    void run();

    /**
     * Checks one entry and, if it is right, handles every Monday to Friday in it. Each day is saved on its own.
     *
     * @throws com.workbench.attendance.repository.RepositoryException if a day cannot be saved, for example because
     *     another user added it at the same moment; the days before it stay saved
     */
    DayEntryResult enter(DayEntryRequest request);
}
