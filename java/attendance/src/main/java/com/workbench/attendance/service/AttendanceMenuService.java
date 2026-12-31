package com.workbench.attendance.service;

public class AttendanceMenuService implements AttendanceMenu {
    private final DayEntry dayEntry;
    private final DayInquiry dayInquiry;
    private final AttendanceReporter reporter;
    private final AttendanceMenuScreens screens;

    public AttendanceMenuService(DayEntry dayEntry, DayInquiry dayInquiry, AttendanceReporter reporter,
            AttendanceMenuScreens screens) {
        this.dayEntry = dayEntry;
        this.dayInquiry = dayInquiry;
        this.reporter = reporter;
        this.screens = screens;
    }

    @Override
    public void run() {
        int option = 0;
        String message = "";
        while (true) {
            // ATTMNU-R01: comes back after each choice, with that choice still filled in, until F3.
            AttendanceMenuScreens.Answer answer = screens.askOption(option, message);
            if (answer.key() == ScreenKey.EXIT) {
                return;
            }
            option = answer.option();
            message = start(option);
        }
    }

    /** Runs the chosen program and returns the message for the menu. */
    private String start(int option) {
        switch (option) {
            // ATTMNU-R02
            case 1 -> {
                dayEntry.run();
                return "";
            }
            // ATTMNU-R03
            case 2 -> {
                dayInquiry.run();
                return "";
            }
            // ATTMNU-R04: always the whole period; the message only means that the report ended without an error.
            case 3 -> {
                reporter.run(AttendancePeriod.FIRST_MONTH, AttendancePeriod.LAST_MONTH);
                return "Report printed";
            }
            // ATTMNU-R05
            default -> {
                return "Choose an option from the list";
            }
        }
    }
}
