package com.workbench.attendance.service;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.NumericDate;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.repository.UnitOfWork;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

public class DayEntryService implements DayEntry {
    private static final String DELETE = "D";
    private static final Set<String> TYPES = Set.of("L", "W", DELETE);

    private final PersonRepository people;
    private final AttendanceDayRepository days;
    private final UnitOfWork unitOfWork;
    private final DayEntryScreens screens;

    public DayEntryService(PersonRepository people, AttendanceDayRepository days, UnitOfWork unitOfWork,
            DayEntryScreens screens) {
        this.people = people;
        this.days = days;
        this.unitOfWork = unitOfWork;
        this.screens = screens;
    }

    @Override
    public void run() {
        // ATTENT-R01: starts empty, and shows the last entry again until F3.
        DayEntryRequest entry = DayEntryRequest.EMPTY;
        DayEntryResult result = DayEntryResult.NONE;
        while (true) {
            DayEntryScreens.Answer answer = screens.askEntry(entry, result);
            if (answer.key() == ScreenKey.EXIT) {
                return;
            }
            entry = answer.request();
            result = enter(entry);
        }
    }

    @Override
    public DayEntryResult enter(DayEntryRequest request) {
        // ATTENT-R03: the person must be on the list. The name is shown even if a later check fails.
        Optional<Person> person = people.find(request.employeeNumber());
        if (person.isEmpty()) {
            return new DayEntryResult("", "Employee not found");
        }
        String message = firstMistake(request).orElseGet(() -> process(request));
        return new DayEntryResult(person.get().name(), message);
    }

    /** ATTENT-R02: the checks after the person, in their fixed order. The reason is never checked. */
    private static Optional<String> firstMistake(DayEntryRequest request) {
        // ATTENT-R04: both dates must exist.
        Optional<LocalDate> from = NumericDate.fromNumber(request.fromDate());
        if (from.isEmpty()) {
            return Optional.of("From date is not a valid date");
        }
        Optional<LocalDate> to = NumericDate.fromNumber(request.toDate());
        if (to.isEmpty()) {
            return Optional.of("To date is not a valid date");
        }
        // ATTENT-R05: the whole range must lie in the period.
        if (from.get().isBefore(AttendancePeriod.FIRST_DAY) || to.get().isAfter(AttendancePeriod.LAST_DAY)) {
            return Optional.of("Dates must be from " + NumericDate.toNumber(AttendancePeriod.FIRST_DAY) + " to "
                    + NumericDate.toNumber(AttendancePeriod.LAST_DAY));
        }
        // ATTENT-R06: equal dates mean one day.
        if (from.get().isAfter(to.get())) {
            return Optional.of("From date is after to date");
        }
        // ATTENT-R07: compared exactly; the screen turns typed letters into capitals.
        if (!TYPES.contains(request.type())) {
            return Optional.of("Type must be L, W or D");
        }
        return Optional.empty();
    }

    private String process(DayEntryRequest request) {
        LocalDate from = NumericDate.fromNumber(request.fromDate()).orElseThrow();
        LocalDate to = NumericDate.fromNumber(request.toDate()).orElseThrow();
        int count = 0;
        for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
            // ATTENT-R08: Saturdays and Sundays are skipped, also when deleting.
            if (isWorkingDay(date) && processDay(request, NumericDate.toNumber(date))) {
                count++;
            }
        }
        // ATTENT-R12: new and replaced days are not told apart.
        return count + (request.type().equals(DELETE) ? " days deleted" : " days saved");
    }

    private static boolean isWorkingDay(LocalDate date) {
        return date.getDayOfWeek().compareTo(DayOfWeek.FRIDAY) <= 0;
    }

    /**
     * ATTENT-R14: one unit of work per day, not per entry, so after a failure the earlier days stay saved.
     *
     * <p>ATTENT-R15: an existing row is locked only in here, so the later of two users wins. If both add the same new
     * day, the second insert fails and the error is passed on.
     *
     * @return whether a row was added, changed or deleted
     */
    private boolean processDay(DayEntryRequest request, int date) {
        // ATTENT-R13: the reason is stored with every day; nothing shows or checks it.
        AttendanceDay day = new AttendanceDay(request.employeeNumber(), date, request.type(), request.reason());
        return unitOfWork.execute(() -> {
            boolean exists = days.findForUpdate(day.key()).isPresent();
            if (request.type().equals(DELETE)) {
                // ATTENT-R11: leave and work from home alike; a day without a row is skipped.
                if (exists) {
                    days.delete(day.key());
                }
                return exists;
            }
            if (exists) {
                // ATTENT-R10: replaces type and reason without a warning.
                days.update(day);
            } else {
                // ATTENT-R09
                days.insert(day);
            }
            return true;
        });
    }
}
