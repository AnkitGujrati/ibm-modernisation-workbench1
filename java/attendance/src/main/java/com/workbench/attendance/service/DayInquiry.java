package com.workbench.attendance.service;

/** Shows who took how many leave and work-from-home days, and the months of a person. Replaces RPG program ATTINQ. */
public interface DayInquiry {
    /** Shows the list again and again until the user presses F3. */
    void run();

    /** Counts the days of the first 500 people. */
    PeopleOverview overview(int fromMonth, int toMonth);
}
