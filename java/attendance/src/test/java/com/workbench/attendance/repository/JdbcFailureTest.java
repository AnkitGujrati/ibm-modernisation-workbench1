package com.workbench.attendance.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.model.AttendancePeriod;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attendance.repository.jdbc.JdbcPersonRepository;
import com.workbench.attendance.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attendance.repository.jdbc.SqlDialect;
import com.workbench.attendance.service.DayEntryRequest;
import com.workbench.attendance.service.DayEntryService;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.Test;

/** What the JDBC code sends and does when the database fails, on a made-up connection. Needs no database. */
public class JdbcFailureTest {
    private static final String LOCK = " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS";
    private static final String NO_WAIT = " WITH UR";

    private final List<String> calls = new ArrayList<>();
    private final List<String> failing = new ArrayList<>();
    private SQLException failure = new SQLException("failed");

    private final Connection connection = fake(Connection.class, (proxy, method, args) -> {
        if (method.getName().equals("getAutoCommit")) {
            return true;
        }
        if (method.getName().equals("prepareStatement")) {
            calls.add((String) args[0]);
            return fake(PreparedStatement.class, (statement, called, values) -> {
                if (called.getName().startsWith("execute")) {
                    throw failure;
                }
                return null;
            });
        }
        String call = method.getName() + (args == null ? "" : " " + args[0]);
        calls.add(call);
        if (failing.contains(call)) {
            throw new SQLException(call);
        }
        return null;
    });

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(JdbcFailureTest.class.getClassLoader(), new Class<?>[] {type},
                handler));
    }

    private RepositoryException readFailsWith(String sqlState) {
        failure = new SQLException("failed", sqlState);
        AttendanceDayRepository days = new JdbcAttendanceDayRepository(connection, SqlDialect.DB2_FOR_I);
        return assertThrows(RepositoryException.class, () -> days.findForUpdate(new AttendanceDayKey(1, 20260401)));
    }

    /** ATTENT-R15: duplicate key, row in use, deadlock and lock timeout can be tried again; nothing else can. */
    @Test
    public void onlyRowsInUseCanBeTriedAgain() {
        for (String state : List.of("23505", "57033", "40001", "HYT00")) {
            assertTrue(state, readFailsWith(state) instanceof RowInUseException);
        }
        for (String state : new String[] {"23513", "08001", "42704", null}) {
            assertFalse(state, readFailsWith(state) instanceof RowInUseException);
        }
    }

    /** ATTENT L7 usage(*update), L84 CHAIN: locked until commit. This checks the text; it was not run on Db2 for i. */
    @Test
    public void theDayToChangeIsLockedOnDb2() {
        readFailsWith("57033");
        assertEquals(1, calls.size());
        assertTrue(calls.get(0), calls.get(0).contains("FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?"));
        assertTrue(calls.get(0), calls.get(0).endsWith(LOCK));
    }

    /** ATTCNT L2, ATTENT L6, ATTINQ L6 and ATTRPT L2 are input files (ATTCNT-R02): no lock and no waiting. */
    @Test
    public void readsDoNotLockOnDb2() {
        PersonRepository people = new JdbcPersonRepository(connection, SqlDialect.DB2_FOR_I);
        AttendanceDayRepository days = new JdbcAttendanceDayRepository(connection, SqlDialect.DB2_FOR_I);
        assertThrows(RepositoryException.class, () -> people.find(1));
        assertThrows(RepositoryException.class, people::findAll);
        assertThrows(RepositoryException.class, () -> days.findBetween(1, 20260400, 20260499));
        assertEquals(3, calls.size());
        for (String sql : calls) {
            assertTrue(sql, sql.endsWith(NO_WAIT));
            assertFalse(sql, sql.contains("FOR UPDATE"));
        }
        assertTrue(calls.get(1), calls.get(1).contains("ORDER BY AEEMPN"));
    }

    @Test
    public void aUnitOfWorkCommitsOnceAfterTheWork() {
        new JdbcUnitOfWork(connection).execute(() -> { calls.add("work"); });
        assertEquals(List.of("setAutoCommit false", "work", "commit", "setAutoCommit true"), calls);
    }

    @Test
    public void aFailedCommitIsRolledBackAndReported() {
        failing.add("commit");
        assertThrows(RepositoryException.class,
                () -> new JdbcUnitOfWork(connection).execute(() -> { calls.add("work"); }));
        assertEquals(List.of("setAutoCommit false", "work", "commit", "rollback", "setAutoCommit true"), calls);
    }

    @Test
    public void aUnitOfWorkCannotBeStartedInsideAnother() {
        UnitOfWork unitOfWork = new JdbcUnitOfWork(connection);
        assertThrows(IllegalStateException.class,
                () -> unitOfWork.execute(() -> unitOfWork.execute(() -> { calls.add("work"); })));
        assertEquals(List.of("setAutoCommit false", "rollback", "setAutoCommit true"), calls);
    }

    /**
     * ATTENT-R15: when the rollback fails too, "Nothing saved" may be untrue, so it must be an error. Turning
     * auto-commit on would save the half-done entry, so that must not happen either.
     */
    @Test
    public void aFailedRollbackIsNotReportedAsNothingSaved() {
        failing.add("rollback");
        failure = new SQLException("locked", "57033");
        PersonRepository people = new PersonRepository() {
            @Override public Optional<Person> find(int number) { return Optional.of(new Person(1, "Anna", "HR")); }

            @Override public List<Person> findAll() { throw new AssertionError(); }
        };
        DayEntryService service = new DayEntryService(people,
                new JdbcAttendanceDayRepository(connection, SqlDialect.DB2_FOR_I), new JdbcUnitOfWork(connection),
                AttendancePeriod.DEFAULT);
        RepositoryException error = assertThrows(RepositoryException.class,
                () -> service.enter(new DayEntryRequest(1, 20260401, 20260401, "L", "")));
        assertFalse(error instanceof RowInUseException);
        assertEquals("rollback", calls.get(calls.size() - 1));
    }

    /** ATTENT-R15: once the commit has succeeded the days are saved, so the user must not see an error. */
    @Test
    public void aFailureAfterTheCommitIsNotReportedAsAFailedSave() {
        failing.add("setAutoCommit true");
        assertEquals("saved", new JdbcUnitOfWork(connection).execute(() -> "saved"));
        assertEquals(List.of("setAutoCommit false", "commit", "setAutoCommit true"), calls);
    }

    /** ATTENT-R15: everything was rolled back, so the user must still see the reason of the failed save. */
    @Test
    public void aFailureAfterTheRollbackDoesNotHideTheFailedSave() {
        failing.add("setAutoCommit true");
        RowInUseException inUse = new RowInUseException("locked");
        assertSame(inUse, assertThrows(RuntimeException.class,
                () -> new JdbcUnitOfWork(connection).execute(() -> { throw inUse; })));
        assertEquals(List.of("setAutoCommit false", "rollback", "setAutoCommit true"), calls);
    }
}
