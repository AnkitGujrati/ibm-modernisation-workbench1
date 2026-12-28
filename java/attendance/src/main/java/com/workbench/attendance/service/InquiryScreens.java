package com.workbench.attendance.service;

/** The two screens of the inquiry. Whatever user interface is built later implements this. */
public interface InquiryScreens {
    PeopleListInput showPeople(PeopleList list);

    /** Returns the key with which the user leaves the screen. */
    ScreenKey showMonths(PersonMonths months);
}
