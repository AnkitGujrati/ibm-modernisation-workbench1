package com.workbench.attsnd.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attsnd.repository.jdbc.JdbcOutboxRepository;
import com.workbench.attsnd.repository.jdbc.JdbcRunGuard;
import com.workbench.attsnd.repository.jdbc.JdbcSentDayRepository;
import com.workbench.attsnd.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attsnd.repository.jdbc.SqlDialect;
import com.workbench.attsnd.support.FakeDatabase;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.Test;

/**
 * The SQL for Db2 for i, its values and the calls of the transaction, caught by a made-up connection. Columns and keys
 * are those of ATDAY.pf and ATSENT.pf. ATTSND L3 opens ATDAY for input only, L4 opens ATSENT for update.
 */
public class Db2SqlTest {
    private static final String COMMITTED = " FOR READ ONLY WITH CS";
    private static final String LOCK = " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS";
    private static final SentDay ROW = new SentDay(1001, 20260414, "L", "R&D", "S", 7, 12302026);

    private final FakeDatabase db = new FakeDatabase();
    private final AttendanceDayRepository days =
            new JdbcAttendanceDayRepository(db.connection, SqlDialect.DB2_FOR_I);
    private final SentDayRepository sentDays = new JdbcSentDayRepository(db.connection, SqlDialect.DB2_FOR_I);
    private final OutboxRepository outbox = new JdbcOutboxRepository(db.connection, SqlDialect.DB2_FOR_I);

    private String sql() {
        assertEquals(1, db.calls.size());
        return db.calls.get(0);
    }

    /** ATTSND-R01, R09, L24 and L52: the next row by the whole key, one at a time, committed rows only, no lock. */
    @Test
    public void theNextDayIsReadByKeyAndOnlyWhenCommitted() {
        db.rows = List.of(Map.of("ADEMPN", 1001, "ADDATE", 20260414, "ADTYPE", "L", "ADREAS", "R&D  "));
        assertEquals(Optional.of(new AttendanceDay(1001, 20260414, "L", "R&D")),
                days.findNext(new DayKey(1001, 20260413)));
        assertEquals("SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY WHERE ADEMPN > ? OR (ADEMPN = ? AND ADDATE > ?)"
                + " ORDER BY ADEMPN, ADDATE FETCH FIRST 1 ROW ONLY" + COMMITTED, sql());
        assertEquals(List.of(1001, 1001, 20260413), db.values);
    }

    /** ATTSND-R06, L59: the full key. */
    @Test
    public void aDayIsLookedUpByItsFullKey() {
        assertEquals(Optional.empty(), days.find(new DayKey(1001, 20260414)));
        assertEquals("SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?" + COMMITTED,
                sql());
        assertEquals(List.of(1001, 20260414), db.values);
    }

    /** L56 and L67: reading on takes no lock; the row is locked when its turn comes. */
    @Test
    public void theNextSentDayIsReadByKey() {
        db.rows = List.of(Map.of("ASEMPN", 1001, "ASDATE", 20260414, "ASTYPE", "L", "ASREAS", "R&D ", "ASSTAT", "S",
                "ASCNT", 7, "ASLAST", 12302026));
        assertEquals(Optional.of(ROW), sentDays.findNext(new DayKey(1001, 20260413)));
        assertEquals("SELECT ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST FROM ATSENT WHERE ASEMPN > ?"
                + " OR (ASEMPN = ? AND ASDATE > ?) ORDER BY ASEMPN, ASDATE FETCH FIRST 1 ROW ONLY" + COMMITTED, sql());
        assertEquals(List.of(1001, 1001, 20260413), db.values);
    }

    /** L27: the chain on a file for update locks the row. */
    @Test
    public void theRowOfADayIsLockedUntilCommit() {
        sentDays.findForUpdate(ROW.key());
        assertEquals("SELECT ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST FROM ATSENT"
                + " WHERE ASEMPN = ? AND ASDATE = ?" + LOCK, sql());
        assertEquals(List.of(1001, 20260414), db.values);
    }

    /** ATTSND-R02, L47: all seven fields, each in its own column. */
    @Test
    public void aNewRowSetsAllSevenColumns() {
        sentDays.insert(ROW);
        assertEquals("INSERT INTO ATSENT (ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", sql());
        assertEquals(List.of(1001, 20260414, "L", "R&D", "S", 7, 12302026), db.values);
    }

    /** ATTSND-R15, L49 and L64: the key does not change. */
    @Test
    public void anUpdateSetsFiveColumnsOfOneDay() {
        sentDays.update(ROW);
        assertEquals("UPDATE ATSENT SET ASTYPE = ?, ASREAS = ?, ASSTAT = ?, ASCNT = ?, ASLAST = ?"
                + " WHERE ASEMPN = ? AND ASDATE = ?", sql());
        assertEquals(List.of("L", "R&D", "S", 7, 12302026, 1001, 20260414), db.values);
    }

    /** ATTSND-R21 (b): the number after the highest one, and not yet marked as sent. */
    @Test
    public void aMessageIsAddedAfterAllOthers() {
        db.rows = List.of(Map.of("AOSEQ", 41L, "AOEMPN", 1, "AODATE", 2, "AOCNT", 3, "AOTEXT", "<x/>", "AOSENT", 4L));
        assertEquals(new OutboxMessage(42, 1001, 20260414, 7, "<a/>", 0), outbox.add(ROW, "<a/>"));
        assertEquals(List.of("SELECT AOSEQ, AOEMPN, AODATE, AOCNT, AOTEXT, AOSENT FROM ATOUT ORDER BY AOSEQ DESC"
                + " FETCH FIRST 1 ROW ONLY" + COMMITTED,
                "INSERT INTO ATOUT (AOSEQ, AOEMPN, AODATE, AOCNT, AOTEXT, AOSENT) VALUES (?, ?, ?, ?, ?, ?)"),
                db.calls);
        assertEquals(List.of(42L, 1001, 20260414, 7, "<a/>", 0L), db.values);
    }

    @Test
    public void theFirstMessageHasNumberOne() {
        assertEquals(1, outbox.add(ROW, "<a/>").sequence());
    }

    /** ATTSND-R21 (b): in the order in which they were noted. */
    @Test
    public void messagesThatAreNotMarkedAreReadInOrder() {
        db.rows = List.of(Map.of("AOSEQ", 9L, "AOEMPN", 1, "AODATE", 2, "AOCNT", 3, "AOTEXT", "<x/>", "AOSENT", 0L));
        assertEquals(List.of(new OutboxMessage(9, 1, 2, 3, "<x/>", 0)), outbox.findUnsent());
        assertEquals("SELECT AOSEQ, AOEMPN, AODATE, AOCNT, AOTEXT, AOSENT FROM ATOUT WHERE AOSENT = 0 ORDER BY AOSEQ"
                + COMMITTED, sql());
    }

    @Test
    public void aMessageIsMarkedOnce() {
        OutboxMessage message = new OutboxMessage(42, 1001, 20260414, 7, "<a/>", 0);
        LocalDateTime moment = LocalDateTime.of(2026, 12, 31, 20, 0, 5);
        outbox.markSent(message, moment);
        assertEquals("UPDATE ATOUT SET AOSENT = ? WHERE AOSEQ = ? AND AOSENT = 0", sql());
        assertEquals(List.of(20261231200005L, 42L), db.values);
        db.changedRows = 0;
        assertThrows(RepositoryException.class, () -> outbox.markSent(message, moment));
    }

    /** ATTSND-R22: a row that is gone and a refused statement are errors, not a silent success. */
    @Test
    public void errorsAreNotSwallowed() {
        db.changedRows = 0;
        assertThrows(RepositoryException.class, () -> sentDays.update(ROW));
        db.error = new SQLException("locked", "57033");
        assertThrows(RepositoryException.class, () -> sentDays.findForUpdate(ROW.key()));
        assertThrows(RepositoryException.class, () -> sentDays.insert(ROW));
        assertThrows(RepositoryException.class, () -> days.findNext(DayKey.START));
        assertThrows(RepositoryException.class, outbox::findUnsent);
    }

    /** ATTSND-R21 (b): both writes between one begin and one commit, or a rollback. */
    @Test
    public void workIsCommittedOrUndoneAsAWhole() {
        UnitOfWork unitOfWork = new JdbcUnitOfWork(db.connection);
        assertEquals("done", unitOfWork.execute(() -> "done"));
        assertEquals(List.of("autoCommit false", "commit", "autoCommit true"), db.calls);
        db.calls.clear();
        assertThrows(ArithmeticException.class, () -> unitOfWork.execute(() -> {
            throw new ArithmeticException("stop");
        }));
        assertEquals(List.of("autoCommit false", "rollback", "autoCommit true"), db.calls);
        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(() -> unitOfWork.execute(() -> "nested")));
        assertEquals("usable again", "done", unitOfWork.execute(() -> "done"));
    }

    /** ATTSND-R21 (b): without transactions the row and the message could not be saved together. */
    @Test
    public void aConnectionWithoutTransactionsIsRefused() {
        db.isolation = Connection.TRANSACTION_NONE;
        assertThrows(RepositoryException.class, () -> new JdbcUnitOfWork(db.connection).execute(() -> "work"));
        assertEquals(List.of(), db.calls);
    }

    /** ATTSND-R23: the row stays locked while the run works, without a commit, and closing gives it up. */
    @Test
    public void aRunHoldsTheRowOfAtrun() {
        db.rows = List.of(Map.of("ARPGM", "ATTSND    "));
        RunGuard guard = new JdbcRunGuard(db.dataSource, SqlDialect.DB2_FOR_I);
        assertEquals(Optional.of("done"), guard.runAlone(() -> {
            db.calls.add("the run");
            return "done";
        }));
        List<String> expected = List.of("autoCommit false", "SELECT ARPGM FROM ATRUN WHERE ARPGM = 'ATTSND'" + LOCK,
                "the run", "close");
        assertEquals(expected, db.calls);
        db.calls.clear();
        assertThrows(ArithmeticException.class, () -> guard.runAlone(() -> {
            db.calls.add("the run");
            throw new ArithmeticException("stop");
        }));
        assertEquals("also after a break", expected, db.calls);
    }

    /** ATTSND-R23: SQL0913 with state 57033 means that the row is in use. Any other error is an error. */
    @Test
    public void onlyARowInUseMeansThatAnotherRunIsActive() {
        RunGuard guard = new JdbcRunGuard(db.dataSource, SqlDialect.DB2_FOR_I);
        db.error = new SQLException("Row or object in use", "57033", -913);
        assertEquals(Optional.empty(), guard.runAlone(() -> {
            throw new AssertionError("must not run");
        }));
        assertEquals("close", db.calls.get(db.calls.size() - 1));
        db.error = new SQLException("No authority", "42501", -551);
        assertThrows(RepositoryException.class, () -> guard.runAlone(() -> "must not run"));
        db.error = null;
        RepositoryException noRow = assertThrows(RepositoryException.class, () -> guard.runAlone(() -> "no row"));
        assertTrue(noRow.getMessage(), noRow.getMessage().contains("ATRUN"));
    }
}
