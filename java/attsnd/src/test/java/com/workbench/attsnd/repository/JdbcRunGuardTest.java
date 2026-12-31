package com.workbench.attsnd.repository;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.repository.jdbc.JdbcRunGuard;
import com.workbench.attsnd.repository.jdbc.SqlDialect;
import com.workbench.attsnd.service.SendResult;
import com.workbench.attsnd.support.FakeDatabase;
import com.workbench.attsnd.support.Job;
import com.workbench.attsnd.support.MemoryStore;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.Before;
import org.junit.Test;

/**
 * ATTSND-R23 (changed): the lock on ATRUN in every outcome of a run, with a made-up connection that can fail.
 * H2SenderTest has the real locks.
 */
public class JdbcRunGuardTest {
    private static final String LOCK_ROW = "SELECT ARPGM FROM ATRUN WHERE ARPGM = 'ATTSND'"
            + " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS";
    private static final List<String> COMPLETE =
            List.of("autoCommit false", LOCK_ROW, "the run", "rollback", "close");
    private static final List<String> NOT_STARTED = List.of("autoCommit false", LOCK_ROW, "rollback", "close");

    private final FakeDatabase db = new FakeDatabase();
    private final RunGuard guard = new JdbcRunGuard(db.dataSource, SqlDialect.DB2_FOR_I);

    @Before
    public void theRowIsThere() {
        db.rows = List.of(Map.of("ARPGM", "ATTSND    "));
    }

    private String work() {
        db.calls.add("the run");
        return "done";
    }

    /** What a driver can do wrong at the end: rollback fails, close fails, both fail, or close fails unchecked. */
    private void eachFailureAtTheEnd(Runnable check) {
        SQLException rollback = new SQLException("rollback failed", "08003");
        SQLException close = new SQLException("close refused", "25000");
        for (Exception[] pair : new Exception[][] {{rollback, null}, {null, close}, {rollback, close},
                {null, new IllegalStateException("pool closed")}}) {
            db.rollbackError = pair[0];
            db.closeError = pair[1];
            db.calls.clear();
            check.run();
        }
    }

    /** The row stays locked while the run works. Then the transaction is ended first and the connection closed. */
    @Test
    public void aRunHoldsTheRowOfAtrun() {
        assertEquals(Optional.of("done"), guard.runAlone(this::work));
        assertEquals(COMPLETE, db.calls);
    }

    @Test
    public void aRunThatBreaksOffGivesUpTheRow() {
        assertThrows(ArithmeticException.class, () -> guard.runAlone(() -> {
            work();
            throw new ArithmeticException("stop");
        }));
        assertEquals(COMPLETE, db.calls);
        db.calls.clear();
        assertThrows("an Error too", StackOverflowError.class, () -> guard.runAlone(() -> {
            work();
            throw new StackOverflowError();
        }));
        assertEquals(COMPLETE, db.calls);
    }

    /** Without transactions the lock would not be kept, so the row is not even read. */
    @Test
    public void aConnectionWithoutTransactionsIsRefused() {
        db.isolation = Connection.TRANSACTION_NONE;
        RepositoryException refused = assertThrows(RepositoryException.class, () -> guard.runAlone(this::work));
        assertTrue(refused.getMessage(), refused.getMessage().contains("isolation level"));
        assertEquals(List.of("autoCommit false", "rollback", "close"), db.calls);
    }

    /** SQL0913, state 57033: the row or the table is in use. The database does not say by whom. */
    @Test
    public void aRowInUseGivesAnEmptyResultAndTheWorkDoesNotStart() {
        db.error = new SQLException("Row or object in use", "57033", -913);
        assertEquals(Optional.empty(), guard.runAlone(this::work));
        assertEquals(NOT_STARTED, db.calls);
        eachFailureAtTheEnd(() -> {
            assertEquals(Optional.empty(), guard.runAlone(this::work));
            assertEquals(NOT_STARTED, db.calls);
        });
    }

    /** State 42501, no authority: an error with its cause, not a silent end of the job. */
    @Test
    public void anyOtherSqlErrorIsAnErrorWithItsCause() {
        db.error = new SQLException("No authority", "42501", -551);
        RepositoryException failed = assertThrows(RepositoryException.class, () -> guard.runAlone(this::work));
        assertSame(db.error, failed.getCause());
        assertEquals(NOT_STARTED, db.calls);
    }

    @Test
    public void withoutTheRowTheWorkDoesNotStart() {
        db.rows = List.of();
        RepositoryException noRow = assertThrows(RepositoryException.class, () -> guard.runAlone(this::work));
        assertTrue(noRow.getMessage(), noRow.getMessage().contains("ATRUN has no row"));
        assertEquals(NOT_STARTED, db.calls);
    }

    /** ATTSND-R24: the messages are sent, so their count and the days not sent must reach the job message. */
    @Test
    public void afterACompleteRunAFailureAtTheEndDoesNotLoseTheResult() {
        eachFailureAtTheEnd(() -> {
            Job job = new Job(new MemoryStore() {
                @Override public RunGuard runGuard() {
                    return guard;
                }
            });
            job.day(1001, 20260414, "L", "").day(1002, 20260414, "l", "").day(1003, 20260414, "W", "");
            assertEquals(new SendResult(2, List.of(new DayKey(1002, 20260414))), job.run());
            assertEquals(2, job.queue.size());
            assertEquals(NOT_STARTED, db.calls);
        });
    }

    /** ATTSND-R22: the caller gets the error of the run itself; the one at the end only goes along with it. */
    @Test
    public void afterABreakTheErrorOfTheRunIsKept() {
        eachFailureAtTheEnd(() -> {
            RuntimeException stop = new ArithmeticException("stop");
            RuntimeException thrown = assertThrows(RuntimeException.class, () -> guard.runAlone(() -> {
                work();
                throw stop;
            }));
            assertSame(stop, thrown);
            Exception atTheEnd = db.rollbackError != null ? db.rollbackError : db.closeError;
            assertArrayEquals(new Throwable[] {atTheEnd}, thrown.getSuppressed());
            assertEquals(COMPLETE, db.calls);
        });
    }
}
