package com.workbench.attendance.service;

import java.util.Set;

/** The two inquiry screens. Whatever user interface is built later implements this. */
public interface DayInquiryScreens {
    /** Shows the people and waits for the user. */
    PeopleAnswer askPeople(PeopleOverview overview, String message);

    /** Shows the months of one person and returns the key pressed. */
    ScreenKey showMonths(PersonMonths months);

    /**
     * The answer to the people screen. Only Enter sends input; for other keys the rest is ignored.
     *
     * @param fromMonth yyyymm, the month shown if the user did not change it
     * @param toMonth yyyymm, the month shown if the user did not change it
     * @param chosenEmployees numbers of the people with option 5
     */
    record PeopleAnswer(ScreenKey key, int fromMonth, int toMonth, Set<Integer> chosenEmployees) {
        public PeopleAnswer {
            chosenEmployees = Set.copyOf(chosenEmployees);
        }
    }
}
