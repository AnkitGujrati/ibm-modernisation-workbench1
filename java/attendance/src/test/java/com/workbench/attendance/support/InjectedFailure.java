package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.repository.AttendanceDayRepository;
import java.util.List;
import java.util.Optional;

/** The error that a test makes happen while a range of days is being saved. */
public class InjectedFailure extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public enum Moment { BEFORE_THE_WRITE, AFTER_THE_WRITE }

    /** Days whose insert, update or delete fails on one date. */
    public static AttendanceDayRepository on(int date, Moment moment, AttendanceDayRepository real) {
        return new AttendanceDayRepository() {
            private void change(int changedDate, Runnable write) {
                if (changedDate != date || moment == Moment.AFTER_THE_WRITE) {
                    write.run();
                }
                if (changedDate == date) {
                    throw new InjectedFailure();
                }
            }

            @Override public List<AttendanceDay> findByEmployee(int employee, int first, int last) {
                return real.findByEmployee(employee, first, last);
            }

            @Override public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
                return real.findForUpdate(key);
            }

            @Override public void insert(AttendanceDay day) { change(day.date(), () -> real.insert(day)); }

            @Override public void update(AttendanceDay day) { change(day.date(), () -> real.update(day)); }

            @Override public void delete(AttendanceDayKey key) { change(key.date(), () -> real.delete(key)); }
        };
    }
}
