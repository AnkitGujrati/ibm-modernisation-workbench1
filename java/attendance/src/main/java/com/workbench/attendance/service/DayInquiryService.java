package com.workbench.attendance.service;

import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.NumericMonth;
import com.workbench.attendance.repository.PersonRepository;
import java.util.ArrayList;
import java.util.List;

public class DayInquiryService implements DayInquiry {
    private final PersonRepository people;
    private final DayCounter dayCounter;
    private final AttendancePeriod period;

    public DayInquiryService(PersonRepository people, DayCounter dayCounter, AttendancePeriod period) {
        this.people = people;
        this.dayCounter = dayCounter;
        this.period = period;
    }

    @Override
    public void run(InquiryScreens screens) {
        // ATTINQ-R02 (changed): starts with the whole period of the setting.
        int fromMonth = period.firstMonth();
        int toMonth = period.lastMonth();
        String message = "";
        while (true) {
            // ATTINQ-R02, ATTINQ-R11: read and counted again after every return, without a common snapshot.
            PeopleList list = listPeople(fromMonth, toMonth, message);
            PeopleListInput input = screens.showPeople(list);
            // ATTINQ-R09: F3 ends the inquiry.
            if (input.key() == ScreenKey.EXIT) {
                return;
            }
            message = "";
            // ATTINQ-R10: F12 only refreshes the list; the months in use stay.
            if (input.key() == ScreenKey.CANCEL) {
                continue;
            }
            if (!isInPeriod(input.fromMonth(), input.toMonth())) {
                // ATTINQ-R01 (changed): the months in use stay, and options typed at the same time are lost.
                message = "Months must be from " + period.firstMonth() + " to " + period.lastMonth();
                continue;
            }
            // ATTINQ-R02: the new months already apply to the options.
            fromMonth = input.fromMonth();
            toMonth = input.toMonth();
            // ATTINQ-R09: F3 on the months screen ends the whole inquiry too.
            if (showChosenPeople(screens, list, input, fromMonth, toMonth) == ScreenKey.EXIT) {
                return;
            }
        }
    }

    /** ATTINQ-R01: compares plain numbers, as the RPG does. */
    private boolean isInPeriod(int fromMonth, int toMonth) {
        return fromMonth >= period.firstMonth() && toMonth <= period.lastMonth() && fromMonth <= toMonth;
    }

    private PeopleList listPeople(int fromMonth, int toMonth, String message) {
        // ATTINQ-R03 (changed): everyone in number order, without the limit of 500.
        // ATTINQ-R04: number, name, department and both counts, also when they are 0.
        List<PersonLine> lines = people.findAll().stream()
                .map(person -> new PersonLine(person, dayCounter.count(person.number(), fromMonth, toMonth)))
                .toList();
        // ATTINQ-R05 (changed): the totals may pass 99999.
        return new PeopleList(fromMonth, toMonth, lines, DayTotals.of(lines), message);
    }

    /** Returns EXIT if the user pressed F3 on a months screen, otherwise ENTER. */
    private ScreenKey showChosenPeople(
            InquiryScreens screens, PeopleList list, PeopleListInput input, int fromMonth, int toMonth) {
        // ATTINQ-R06: everyone with option 5, in the order of the list; other values are skipped.
        for (PersonLine line : list.lines()) {
            if (input.asksMonthsOf(line)
                    && screens.showMonths(monthsOf(line, fromMonth, toMonth)) == ScreenKey.EXIT) {
                return ScreenKey.EXIT;
            }
            // ATTINQ-R08: F12 does the same as Enter and goes on to the next chosen person.
        }
        return ScreenKey.ENTER;
    }

    private PersonMonths monthsOf(PersonLine line, int fromMonth, int toMonth) {
        // ATTINQ-R07 (changed): a line for every calendar month, also without days.
        List<MonthLine> months = new ArrayList<>();
        for (int month = fromMonth; month <= toMonth; month = NumericMonth.next(month)) {
            months.add(new MonthLine(month, dayCounter.count(line.person().number(), month, month)));
        }
        return new PersonMonths(line.person(), months);
    }
}
