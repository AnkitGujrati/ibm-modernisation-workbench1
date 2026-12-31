package com.workbench.attendance.service;

import com.workbench.attendance.model.FieldLimits;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.PersonRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class DayInquiryService implements DayInquiry {
    private static final int MOST_PEOPLE = 500;
    private static final String WRONG_MONTHS =
            "Months must be from " + AttendancePeriod.FIRST_MONTH + " to " + AttendancePeriod.LAST_MONTH;

    private final PersonRepository people;
    private final DayCounter dayCounter;
    private final DayInquiryScreens screens;

    public DayInquiryService(PersonRepository people, DayCounter dayCounter, DayInquiryScreens screens) {
        this.people = people;
        this.dayCounter = dayCounter;
        this.screens = screens;
    }

    @Override
    public void run() {
        // ATTINQ-R01: every start shows the whole period.
        PeopleOverview overview = overview(AttendancePeriod.FIRST_MONTH, AttendancePeriod.LAST_MONTH);
        String message = "";
        while (true) {
            DayInquiryScreens.PeopleAnswer answer = screens.askPeople(overview, message);
            if (answer.key() == ScreenKey.EXIT) {
                return;
            }
            int fromMonth = overview.fromMonth();
            int toMonth = overview.toMonth();
            message = "";
            // ATTINQ-R04: F12 does not go back. It sends no input, so the list is only refreshed.
            if (answer.key() == ScreenKey.ENTER) {
                if (areAllowed(answer.fromMonth(), answer.toMonth())) {
                    fromMonth = answer.fromMonth();
                    toMonth = answer.toMonth();
                    if (showChosen(overview.people(), answer.chosenEmployees(), fromMonth, toMonth)
                            == ScreenKey.EXIT) {
                        return;
                    }
                } else {
                    // ATTINQ-R02: the last valid months stay, and the options are ignored.
                    message = WRONG_MONTHS;
                }
            }
            // ATTINQ-R03: counted again every time, also after a mistake.
            overview = overview(fromMonth, toMonth);
        }
    }

    /** ATTINQ-R02: together these tests let only the months 04 to 12 of 2026 through. */
    private static boolean areAllowed(int fromMonth, int toMonth) {
        return fromMonth >= AttendancePeriod.FIRST_MONTH && toMonth <= AttendancePeriod.LAST_MONTH
                && fromMonth <= toMonth;
    }

    @Override
    public PeopleOverview overview(int fromMonth, int toMonth) {
        // ATTINQ-R05: everybody by number, also without any days.
        // ATTINQ-R06: people after the first 500 are left out without a message.
        // ATTINQ-R08: with nobody on the list there are no lines and the totals are zero.
        List<PersonDays> lines = people.findAll().stream()
                .limit(MOST_PEOPLE)
                .map(person -> new PersonDays(person, dayCounter.count(person.number(), fromMonth, toMonth)))
                .toList();
        // ATTINQ-R07: a total of more than five digits stops the program.
        int leave = lines.stream().mapToInt(line -> line.days().leave()).sum();
        int workFromHome = lines.stream().mapToInt(line -> line.days().workFromHome()).sum();
        return new PeopleOverview(fromMonth, toMonth, lines, new DayCounts(
                FieldLimits.number(leave, 5, "TLEAV"), FieldLimits.number(workFromHome, 5, "TWFH")));
    }

    /**
     * ATTINQ-R09: shows the months of each chosen person, in the order of the list.
     *
     * @return the last key pressed; F3 also skips the people still to come
     */
    private ScreenKey showChosen(List<PersonDays> lines, Set<Integer> chosen, int fromMonth, int toMonth) {
        for (PersonDays line : lines) {
            if (chosen.contains(line.person().number())) {
                // ATTINQ-R11: the person on the chosen line.
                PersonMonths months = months(line.person(), fromMonth, toMonth);
                // ATTINQ-R10: Enter and F12 both go on; F3 leaves the inquiry.
                if (screens.showMonths(months) == ScreenKey.EXIT) {
                    return ScreenKey.EXIT;
                }
            }
        }
        return ScreenKey.ENTER;
    }

    /** ATTINQ-R12: one line per month, also without days. Adding one is enough, as all months are in one year. */
    private PersonMonths months(Person person, int fromMonth, int toMonth) {
        List<MonthDays> months = new ArrayList<>();
        for (int month = fromMonth; month <= toMonth; month++) {
            months.add(new MonthDays(month, dayCounter.count(person.number(), month, month)));
        }
        return new PersonMonths(person, months);
    }
}
