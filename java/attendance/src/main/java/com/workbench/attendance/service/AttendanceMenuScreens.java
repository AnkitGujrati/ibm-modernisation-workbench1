package com.workbench.attendance.service;

/** The menu screen. Whatever user interface is built later implements this. */
public interface AttendanceMenuScreens {
    /**
     * Shows the menu and waits for the user.
     *
     * @param option the last choice, which stays in the field; 0 is empty
     */
    Answer askOption(int option, String message);

    /** @param option 0 when left empty; ignored for F3 */
    record Answer(ScreenKey key, int option) {
    }
}
