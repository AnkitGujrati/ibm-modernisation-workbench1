package com.workbench.attendance.service;

/** The menu of the leave and work-from-home application. Replaces RPG program ATTMNU. */
public interface AttendanceMenu {
    /** Carries out one option after another until the user presses F3 on the menu. */
    void run(AttendanceScreens screens);
}
