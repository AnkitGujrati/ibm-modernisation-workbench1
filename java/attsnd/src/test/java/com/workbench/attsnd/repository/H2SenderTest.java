package com.workbench.attsnd.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.service.SendResult;
import com.workbench.attsnd.support.BrokenRunCases;
import com.workbench.attsnd.support.BrokenRunCases.Start;
import com.workbench.attsnd.support.FlowCases;
import com.workbench.attsnd.support.H2Store;
import com.workbench.attsnd.support.HrMessageReader;
import com.workbench.attsnd.support.Job;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The sender on H2: what only a real database shows, such as locks, rollback and rows of other users. */
public class H2SenderTest {
    private static final int DATE = 20260414;

    private H2Store db;
    private Job job;

    @Before
    public void openTables() {
        db = H2Store.open();
        job = new Job(db);
    }

    @After
    public void closeTables() {
        if (db != null) {
            db.close();
        }
    }

    @Test
    public void fromTheTablesToTheQueue() {
        FlowCases.fromTheTablesToTheQueue(db);
    }

    @Test
    public void aRunThatStopsHalfwayLeavesNothingHalfDone() {
        FlowCases.stoppedHalfway(db);
    }

    /** ATTSND-R21: the same stops as in BrokenRunTest, 28 + 35 + 21 + 28. */
    @Test
    public void everyStopIsRepairedByTheNextRun() {
        int cases = 0;
        for (Start start : Start.values()) {
            cases += BrokenRunCases.oneStop(start, H2Store::open);
        }
        assertEquals(112, cases);
    }

    @Test
    public void everyStopWhileResendingIsRepairedToo() {
        int cases = 0;
        for (Start start : Start.values()) {
            cases += BrokenRunCases.stopWhileResending(start, H2Store::open);
        }
        assertEquals(24 * 16, cases);
    }

    /** Every value in its own column, read by the other user. */
    @Test
    public void everyColumnHasItsOwnValue() {
        job.day(1234567, 20261009, "W", " R&D").sent(1234567, 20261009, "L", "OLD", "S", 41, 12302026);
        assertEquals(1, job.run().messagesSent());
        assertEquals(List.of("1234567|20261009|W| R&D|S|42|20261231"),
                db.query("SELECT ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST FROM ATSENT"));
        assertEquals(List.of("1|1234567|20261009|42|20261231200005|" + job.queue.get(0)),
                db.query("SELECT AOSEQ, AOEMPN, AODATE, AOCNT, AOSENT, AOTEXT FROM ATOUT"));
        assertEquals(List.of("1234567|20261009|W| R&D"), db.query("SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY"));
    }

    /** ATTSND-R10: by number, whatever the order in which the rows were added; both parts of the key count. */
    @Test
    public void rowsAreReadInTheOrderOfTheKey() {
        job.day(10, 20260401, "L", "").day(9, 20260410, "L", "").day(9, 20260409, "L", "").day(100, 20260101, "L", "");
        job.run();
        assertEquals(List.of("0000009-20260409-00001", "0000009-20260410-00001", "0000010-20260401-00001",
                "0000100-20260101-00001"),
                job.queue.stream().map(text -> HrMessageReader.read(text).number()).toList());
        List<DayKey> sent = new ArrayList<>();
        for (Optional<SentDay> row = db.sentDays().findNext(DayKey.START); row.isPresent();
                row = db.sentDays().findNext(row.get().key())) {
            sent.add(row.get().key());
        }
        assertEquals(List.of(new DayKey(9, 20260409), new DayKey(9, 20260410), new DayKey(10, 20260401),
                new DayKey(100, 20260101)), sent);
    }

    /** ATTSND-R21: the database refuses the message of 1002, so its ATSENT row is not saved either. */
    @Test
    public void withoutTheMessageThereIsNoRow() {
        db.execute("ALTER TABLE ATOUT ADD CONSTRAINT STOP CHECK (AOEMPN <> 1002)");
        job.day(1001, DATE, "L", "").day(1002, DATE, "W", "").sent(1002, DATE, "L", "", "S", 1, 12302026);
        assertThrows(RepositoryException.class, job::run);
        assertEquals(List.of("1001|S|1|20261231", "1002|S|1|12302026"),
                db.query("SELECT ASEMPN, ASSTAT, ASCNT, ASLAST FROM ATSENT ORDER BY ASEMPN"));
        assertEquals(1, job.queue.size());
        db.execute("ALTER TABLE ATOUT DROP CONSTRAINT STOP");
        assertEquals(List.of("Change 0001002-20260414-00002 WFH "), job.runAndRead());
    }

    /** ATTSND-R21: and the other way round, for a new row. */
    @Test
    public void withoutTheRowThereIsNoMessage() {
        db.execute("ALTER TABLE ATSENT ADD CONSTRAINT STOP CHECK (ASEMPN <> 1002)");
        job.day(1001, DATE, "L", "").day(1002, DATE, "L", "");
        assertThrows(RepositoryException.class, job::run);
        assertEquals(List.of("1001"), db.query("SELECT ASEMPN FROM ATSENT"));
        assertEquals(List.of("1001"), db.query("SELECT AOEMPN FROM ATOUT"));
        assertEquals(1, job.queue.size());
    }

    /** ATTSND-R21: when a message goes on the queue, another user already sees its row and the message, not marked. */
    @Test
    public void theRowAndTheMessageAreCommittedBeforeTheMessageIsSent() {
        job.day(1001, DATE, "L", "");
        job.afterSending = text -> {
            assertEquals(List.of("S|1"), db.query("SELECT ASSTAT, ASCNT FROM ATSENT"));
            assertEquals(List.of("0|" + text), db.query("SELECT AOSENT, AOTEXT FROM ATOUT"));
        };
        job.run();
        assertEquals(List.of("20261231200005"), db.query("SELECT AOSENT FROM ATOUT"));
    }

    /** ATTSND-R23: the second run has its own connections. It waits 0.2 seconds here and ends without sending. */
    @Test
    public void aSecondRunEndsWithoutSending() {
        job.day(1001, DATE, "L", "").day(1002, DATE, "L", "");
        Job second = new Job(db);
        job.afterSending = text -> assertEquals(Optional.empty(), second.tryRun(db));
        assertEquals(2, job.run().messagesSent());
        assertEquals(List.of(), second.queue);
        assertEquals(new SendResult(0, List.of()), second.run());
    }

    /** ATTSND-R23: after a run that broke off the lock is gone. */
    @Test
    public void afterABreakTheNextRunCanStart() {
        job.day(1001, DATE, "L", "");
        job.afterSending = text -> {
            throw new IllegalStateException("stop");
        };
        assertThrows(IllegalStateException.class, job::run);
        job.afterSending = text -> { };
        assertEquals(1, job.run().messagesSent());
        assertEquals(job.queue.get(0), job.queue.get(1));
    }

    /** ATTSND-R23: a job that is ended has no time to clean up; the database gives up the lock with the connection. */
    @Test
    public void theLockEndsWithTheConnection() throws SQLException {
        try (Connection ended = db.connect()) {
            ended.setAutoCommit(false);
            try (PreparedStatement lock =
                    ended.prepareStatement("SELECT ARPGM FROM ATRUN WHERE ARPGM = 'ATTSND' FOR UPDATE")) {
                assertTrue(lock.executeQuery().next());
            }
            assertEquals(Optional.empty(), job.tryRun(db));
        }
        assertTrue(job.tryRun(db).isPresent());
    }

    /** ATTSND-R23: nobody gets the lock during a run, and anybody right after it, also when it broke off. */
    @Test
    public void afterEveryRunTheLockIsFreeAtOnce() {
        job.day(1001, DATE, "L", "");
        job.afterSending = text -> assertFalse("during the run", db.isLockFree());
        assertEquals(1, job.run().messagesSent());
        assertTrue("after a run", db.isLockFree());
        job.day(1001, DATE, "W", "");
        job.afterSending = text -> {
            throw new IllegalStateException("stop");
        };
        assertThrows(IllegalStateException.class, job::run);
        assertTrue("after a break", db.isLockFree());
    }

    /** ATTSND-R23: a pool keeps the connection open when it is closed, so the rollback must give up the lock. */
    @Test
    public void theLockIsFreeEvenIfThePoolKeepsTheConnectionOpen() throws SQLException {
        try (Connection pooled = db.connect()) {
            Connection stillOpen = (Connection) Proxy.newProxyInstance(H2SenderTest.class.getClassLoader(),
                    new Class<?>[] {Connection.class}, (proxy, method, args) ->
                            method.getName().equals("close") ? null : method.invoke(pooled, args));
            RunGuard guard = db.runGuard(() -> stillOpen);
            assertEquals(Optional.of(false), guard.runAlone(db::isLockFree));
            assertTrue("after a run", db.isLockFree());
            assertThrows(IllegalStateException.class, () -> guard.runAlone(() -> {
                throw new IllegalStateException("stop");
            }));
            assertTrue("after a break", db.isLockFree());
            assertFalse(pooled.isClosed());
        }
    }

    /** The lock depends on this: CHAR(10) is filled with blanks and must still be equal to the shorter name. */
    @Test
    public void theRowOfAtrunIsFoundByItsShortName() {
        assertEquals(List.of("ATTSND"), db.query("SELECT ARPGM FROM ATRUN WHERE ARPGM = 'ATTSND'"));
    }

    /** Without the row nothing can be locked, so the run must not start. */
    @Test
    public void withoutTheRowOfAtrunNothingIsSent() {
        db.execute("DELETE FROM ATRUN");
        job.day(1001, DATE, "L", "");
        assertThrows(RepositoryException.class, job::run);
        assertEquals(List.of(), job.queue);
    }

    /** scope.md, shared tables: a day that is saved but not committed must not reach HR, nor a deletion or change. */
    @Test
    public void onlyCommittedDaysAreRead() throws SQLException {
        job.day(1001, DATE, "L", "A").day(1002, DATE, "L", "A");
        job.run();
        db.otherUser().setAutoCommit(false);
        job.day(1001, DATE, "W", "B").day(1003, DATE, "L", "A").store.delete(1002, DATE);
        assertEquals(0, job.run().messagesSent());
        db.otherUser().rollback();
        assertEquals(0, job.run().messagesSent());
        job.day(1003, DATE, "L", "A");
        db.otherUser().commit();
        db.otherUser().setAutoCommit(true);
        assertEquals(List.of("Process 0001003-20260414-00001 LEAVE A"), job.runAndRead());
    }

    /** ATTSND-R09: users are not held up by a run, not even for the day that is just being sent. */
    @Test
    public void usersCanGoOnWorkingDuringARun() {
        job.day(1001, DATE, "L", "").day(1002, DATE, "L", "");
        job.afterSending = text -> {
            if (text.contains("0001001-20260414-00001")) {
                job.day(1003, DATE, "W", "").day(1002, DATE, "W", "NOW").store.delete(1001, DATE);
            }
        };
        assertEquals(List.of("Process 0001001-20260414-00001 LEAVE ", "Process 0001002-20260414-00001 WFH NOW",
                "Process 0001003-20260414-00001 WFH ", "Cancel 0001001-20260414-00002 LEAVE "), job.runAndRead());
    }

    /** ATTSND-R22: a row of ATSENT that someone else keeps locked ends the run; what was sent before it stays. */
    @Test
    public void aLockedRowEndsTheRun() throws SQLException {
        job.day(1001, DATE, "L", "").day(1002, DATE, "L", "").sent(1002, DATE, "W", "", "S", 1, 0)
                .day(1003, DATE, "L", "");
        db.otherUser().setAutoCommit(false);
        db.execute("UPDATE ATSENT SET ASCNT = 1 WHERE ASEMPN = 1002");
        assertThrows(RepositoryException.class, job::run);
        db.otherUser().rollback();
        db.otherUser().setAutoCommit(true);
        assertEquals(List.of("1001", "1002"), db.query("SELECT ASEMPN FROM ATSENT ORDER BY ASEMPN"));
        assertEquals(1, job.queue.size());
        assertEquals(List.of("Change 0001002-20260414-00002 LEAVE ", "Process 0001003-20260414-00001 LEAVE "),
                job.runAndRead());
    }

    /** ATTSND-R21: 9, 10 and 11 in the order of numbers, message 8 is marked already, and the next number is 12. */
    @Test
    public void theOutboxIsReadInTheOrderOfItsNumbers() {
        for (int number : new int[] {10, 8, 11, 9}) {
            db.execute("INSERT INTO ATOUT (AOSEQ, AOEMPN, AODATE, AOCNT, AOTEXT, AOSENT) VALUES (?, ?, ?, ?, ?, ?)",
                    number, 20 - number, DATE, 1, "<m" + number + "/>", number == 8 ? 20261230200000L : 0L);
        }
        assertEquals(List.of("<m9/>", "<m10/>", "<m11/>"),
                db.outbox().findUnsent().stream().map(OutboxMessage::text).toList());
        job.day(1001, DATE, "L", "");
        assertEquals(4, job.run().messagesSent());
        assertEquals(List.of("<m9/>", "<m10/>", "<m11/>"), job.queue.subList(0, 3));
        assertEquals(List.of("8|20261230200000", "9|20261231200005", "10|20261231200005", "11|20261231200005",
                "12|20261231200005"), db.query("SELECT AOSEQ, AOSENT FROM ATOUT ORDER BY AOSEQ"));
        assertThrows("marked once only", RepositoryException.class,
                () -> db.outbox().markSent(db.allMessages().get(0), job.now));
    }

    /** ATTSND-R19: the longest message, 486 characters, comes back complete. */
    @Test
    public void theLongestMessageFitsInItsColumn() {
        job.day(9999999, 99999999, "L", "&".repeat(30));
        job.afterSending = text -> {
            throw new IllegalStateException("stop");
        };
        assertThrows(IllegalStateException.class, job::run);
        job.afterSending = text -> { };
        job.run();
        assertEquals(486, job.queue.get(1).length());
        assertEquals(job.queue.get(0), job.queue.get(1));
    }

    /** The connection is left as it was found, after success and after an error. */
    @Test
    public void theConnectionKeepsItsSetting() throws SQLException {
        job.day(1001, DATE, "L", "");
        job.run();
        assertTrue(db.underTest().getAutoCommit());
        assertThrows(ArithmeticException.class, () -> db.unitOfWork().execute(() -> {
            throw new ArithmeticException("stop");
        }));
        assertTrue(db.underTest().getAutoCommit());
    }
}
