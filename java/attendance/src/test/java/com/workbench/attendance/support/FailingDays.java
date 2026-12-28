package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.repository.AttendanceDayRepository;
import java.util.List;
import java.util.Optional;

/** Passes everything on, but fails on the day with one date, at one moment. */
public class FailingDays implements AttendanceDayRepository {
    public enum Moment { READ, BEFORE_THE_WRITE, AFTER_THE_WRITE }

    /** An error that has nothing to do with a row in use. */
    public static class InjectedFailure extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    private final AttendanceDayRepository real;
    private final int date;
    private final Moment moment;
    private final RuntimeException failure;

    public FailingDays(AttendanceDayRepository real, int date, Moment moment, RuntimeException failure) {
        this.real = real;
        this.date = date;
        this.moment = moment;
        this.failure = failure;
    }

    private void failAt(Moment now, int day) {
        if (now == moment && day == date) {
            throw failure;
        }
    }

    private void write(int day, Runnable change) {
        failAt(Moment.BEFORE_THE_WRITE, day);
        change.run();
        failAt(Moment.AFTER_THE_WRITE, day);
    }

    @Override public List<AttendanceDay> findBetween(int employeeNumber, int firstDate, int lastDate) {
        return real.findBetween(employeeNumber, firstDate, lastDate);
    }

    @Override public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
        failAt(Moment.READ, key.date());
        return real.findForUpdate(key);
    }

    @Override public void add(AttendanceDay day) { write(day.date(), () -> real.add(day)); }

    @Override public void update(AttendanceDay day) { write(day.date(), () -> real.update(day)); }

    @Override public void delete(AttendanceDayKey key) { write(key.date(), () -> real.delete(key)); }
}
