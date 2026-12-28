package com.workbench.attendance.service;

import com.workbench.attendance.model.AttendancePeriod;
import java.util.OptionalInt;

public class AttendanceMenuService implements AttendanceMenu {
    private final DayEntry dayEntry;
    private final DayInquiry dayInquiry;
    private final DayReporting dayReporting;
    private final AttendancePeriod period;

    public AttendanceMenuService(DayEntry dayEntry, DayInquiry dayInquiry, DayReporting dayReporting,
            AttendancePeriod period) {
        this.dayEntry = dayEntry;
        this.dayInquiry = dayInquiry;
        this.dayReporting = dayReporting;
        this.period = period;
    }

    @Override
    public void run(AttendanceScreens screens) {
        // ATTMNU-R01 (changed): F3 ends the menu. The option is empty every time; only the message stays.
        OptionalInt option = screens.askOption("");
        while (option.isPresent()) {
            String message = carryOut(option.getAsInt(), screens);
            option = screens.askOption(message);
        }
    }

    /** Returns the message for the menu, or empty. */
    private String carryOut(int option, AttendanceScreens screens) {
        switch (option) {
            case 1 -> { // ATTMNU-R02
                dayEntry.run(screens);
                return "";
            }
            case 2 -> { // ATTMNU-R03
                dayInquiry.run(screens);
                return "";
            }
            case 3 -> {
                // ATTMNU-R04 (changed): the months of the period setting; the user does not choose them.
                dayReporting.run(period.firstMonth(), period.lastMonth());
                return "Report printed"; // ATTMNU-R05: also when there was nobody to list.
            }
            default -> {
                return "Choose an option from the list"; // ATTMNU-R06
            }
        }
    }
}
