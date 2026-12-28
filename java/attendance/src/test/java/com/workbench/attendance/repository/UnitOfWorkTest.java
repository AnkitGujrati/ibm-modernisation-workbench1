package com.workbench.attendance.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.support.EveryStore;
import java.util.List;
import org.junit.Test;

/** ATTENT-R15 (changed), all or none, for changes that touch the same row more than once. */
public class UnitOfWorkTest extends EveryStore {
    @Test
    public void severalChangesOfTheSameRowAreAllUndone() {
        db.add(day(1, 20260401, "L", "OLD"));
        AttendanceDayRepository days = db.days();
        RuntimeException failure = new RuntimeException("stop");
        Runnable work = () -> {
            days.update(day(1, 20260401, "W", "ONE"));
            days.delete(new AttendanceDayKey(1, 20260401));
            days.add(day(1, 20260401, "W", "TWO"));
            days.add(day(1, 20260402, "W", "NEW"));
            days.delete(new AttendanceDayKey(1, 20260402));
            throw failure;
        };
        assertSame(failure, assertThrows(RuntimeException.class, () -> db.unitOfWork().execute(work)));
        assertEquals(List.of(day(1, 20260401, "L", "OLD")), db.allDays());
    }

    /** A row that is not there cannot be changed or deleted. */
    @Test
    public void changingAMissingRowIsAnError() {
        assertThrows(RepositoryException.class, () -> db.days().update(day(1, 20260401, "L", "")));
        assertThrows(RepositoryException.class, () -> db.days().delete(new AttendanceDayKey(1, 20260401)));
        assertEquals(List.of(), db.allDays());
    }
}
