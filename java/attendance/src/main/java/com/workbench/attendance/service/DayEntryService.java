package com.workbench.attendance.service;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.NumericDate;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.repository.RowInUseException;
import com.workbench.attendance.repository.UnitOfWork;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

public class DayEntryService implements DayEntry {
    private static final String DELETE = "D";
    private static final Set<String> TYPES = Set.of(AttendanceDay.LEAVE, AttendanceDay.WORK_FROM_HOME, DELETE);
    private static final Set<DayOfWeek> WEEKEND = Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);

    private final PersonRepository people;
    private final AttendanceDayRepository days;
    private final UnitOfWork unitOfWork;
    private final AttendancePeriod period;

    public DayEntryService(PersonRepository people, AttendanceDayRepository days, UnitOfWork unitOfWork,
            AttendancePeriod period) {
        this.people = people;
        this.days = days;
        this.unitOfWork = unitOfWork;
        this.period = period;
    }

    @Override
    public void run(DayEntryScreen screen) {
        // ATTENT-R01: one entry after another; F3 ends without saving what is on the screen.
        DayEntryResult result = DayEntryResult.START;
        Optional<DayEntryRequest> request = screen.askDays(result);
        while (request.isPresent()) {
            result = enter(request.get());
            request = screen.askDays(result);
        }
    }

    @Override
    public DayEntryResult enter(DayEntryRequest request) {
        // ATTENT-R02: the first check, also when deleting.
        Optional<Person> person = people.find(request.employeeNumber());
        if (person.isEmpty()) {
            return new DayEntryResult(request, "", "Employee not found");
        }
        // ATTENT-R03: the name is shown from here on, also when a later check fails.
        String name = person.get().name();
        Optional<String> mistake = findMistake(request);
        if (mistake.isPresent()) {
            return new DayEntryResult(request, name, mistake.get());
        }
        int count;
        try {
            // ATTENT-R15 (changed): all days of the entry are saved together, or none.
            count = unitOfWork.execute(() -> saveDays(request));
        } catch (RowInUseException e) {
            return new DayEntryResult(request, name, "Nothing saved, days in use. Try again");
        }
        // ATTENT-R14: the number of days changed, also when it is 0 or 1.
        String message = count + (isDelete(request) ? " days deleted" : " days saved");
        // ATTENT-R01 (changed): only the type is cleared, so that a D is not used for the next person by accident.
        return new DayEntryResult(request.withoutType(), name, message);
    }

    /** Returns the message for the first mistake, or empty if the entry can be saved. */
    private Optional<String> findMistake(DayEntryRequest request) {
        // ATTENT-R04
        if (NumericDate.parse(request.fromDate()).isEmpty()) {
            return Optional.of("From date is not a valid date");
        }
        // ATTENT-R05
        if (NumericDate.parse(request.toDate()).isEmpty()) {
            return Optional.of("To date is not a valid date");
        }
        // ATTENT-R06 (changed): the limits come from the period setting. Past months stay open.
        if (request.fromDate() < period.firstDay() || request.toDate() > period.lastDay()) {
            return Optional.of("Dates must be from " + period.firstDay() + " to " + period.lastDay());
        }
        // ATTENT-R07: also catches a first day after the period or a last day before it.
        if (request.fromDate() > request.toDate()) {
            return Optional.of("From date is after to date");
        }
        // ATTENT-R08
        if (!TYPES.contains(request.type())) {
            return Optional.of("Type must be L, W or D");
        }
        return Optional.empty();
    }

    /** Returns the number of days saved or deleted. */
    private int saveDays(DayEntryRequest request) {
        LocalDate first = NumericDate.parse(request.fromDate()).orElseThrow();
        LocalDate last = NumericDate.parse(request.toDate()).orElseThrow();
        int count = 0;
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            // ATTENT-R09: weekends are skipped; public holidays are not known here.
            if (!WEEKEND.contains(date.getDayOfWeek()) && saveDay(request, NumericDate.toNumber(date))) {
                count++;
            }
        }
        return count;
    }

    /** Returns whether a row was added, changed or deleted. */
    private boolean saveDay(DayEntryRequest request, int date) {
        AttendanceDayKey key = new AttendanceDayKey(request.employeeNumber(), date);
        boolean exists = days.findForUpdate(key).isPresent();
        if (isDelete(request)) {
            // ATTENT-R12: deleted whatever its type. ATTENT-R13: a day that was never recorded is not counted.
            if (exists) {
                days.delete(key);
            }
            return exists;
        }
        AttendanceDay day = new AttendanceDay(request.employeeNumber(), date, request.type(), request.reason());
        if (exists) {
            days.update(day); // ATTENT-R10: replaces type and reason, also with a blank reason.
        } else {
            days.add(day); // ATTENT-R11
        }
        return true;
    }

    private static boolean isDelete(DayEntryRequest request) {
        return request.type().equals(DELETE);
    }
}
