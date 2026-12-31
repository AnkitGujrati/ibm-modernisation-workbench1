package com.workbench.attendance.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attendance.repository.jdbc.JdbcPersonRepository;
import com.workbench.attendance.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attendance.repository.jdbc.SqlDialect;
import com.workbench.attendance.support.InjectedFailure;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * The SQL and its values in the dialect for Db2 for i, and the calls of the transaction, caught by a made-up
 * connection. ATTENT opens ATDAY for update (L7), so its chain locks; ATTCNT L2, ATTENT L6, ATTINQ L6 and ATTRPT L2
 * open for input only. This checks the text; it does not prove that Db2 for i accepts it.
 */
public class Db2SqlTest {
    private static final String LOCK = " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS";
    private static final String NO_WAIT = " FOR READ ONLY WITH UR";

    private final List<String> sent = new ArrayList<>();
    private final List<Object> values = new ArrayList<>();
    private final List<String> transaction = new ArrayList<>();
    private int changedRows = 1;

    private final Connection connection = fake(Connection.class, (proxy, method, args) -> {
        switch (method.getName()) {
            case "prepareStatement":
                sent.add((String) args[0]);
                return statement();
            case "getAutoCommit":
                return true;
            case "setAutoCommit":
                transaction.add("autoCommit " + args[0]);
                return null;
            default:
                transaction.add(method.getName());
                return null;
        }
    });

    private final AttendanceDayRepository days =
            new JdbcAttendanceDayRepository(connection, SqlDialect.DB2_FOR_I);

    private PreparedStatement statement() {
        return fake(PreparedStatement.class, (proxy, method, args) -> switch (method.getName()) {
            case "setObject" -> {
                assertEquals("values are set in order", args[0], values.size() + 1);
                values.add(args[1]);
                yield null;
            }
            case "executeQuery" -> fake(ResultSet.class, (p, m, a) -> m.getName().equals("next") ? false : null);
            case "executeUpdate" -> changedRows;
            default -> null;
        });
    }

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(Db2SqlTest.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    /** ATTENT L84, usage(*update): the row is locked from the chain on. */
    @Test
    public void theDayToChangeIsLockedUntilCommit() {
        days.findForUpdate(new AttendanceDayKey(1001, 20260430));
        assertTrue(sent.get(0), sent.get(0).contains("FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?"));
        assertTrue(sent.get(0), sent.get(0).endsWith(LOCK));
        assertEquals(List.of(1001, 20260430), values);
    }

    /** ATTCNT L18-L30 reads one person in date order without locks. */
    @Test
    public void countingReadsOnePersonWithoutLocks() {
        days.findByEmployee(1001, 20260400, 20261299);
        assertTrue(sent.get(0), sent.get(0).endsWith("WHERE ADEMPN = ? AND ADDATE BETWEEN ? AND ? ORDER BY ADDATE"
                + NO_WAIT));
        assertEquals(List.of(1001, 20260400, 20261299), values);
    }

    /** ATTENT L42, ATTINQ L76 and ATTRPT L13: ATEMP is only read, in order of number. */
    @Test
    public void peopleAreReadWithoutLocks() {
        JdbcPersonRepository people = new JdbcPersonRepository(connection, SqlDialect.DB2_FOR_I);
        people.find(1001);
        people.findAll();
        assertTrue(sent.get(0), sent.get(0).endsWith("FROM ATEMP WHERE AEEMPN = ?" + NO_WAIT));
        assertTrue(sent.get(1), sent.get(1).endsWith("FROM ATEMP ORDER BY AEEMPN" + NO_WAIT));
        for (String sql : sent) {
            assertFalse(sql, sql.contains("FOR UPDATE"));
        }
        assertEquals(List.of(1001), values);
    }

    /** ATTENT L95-L99: every value goes into its own column. */
    @Test
    public void anInsertSetsAllFourColumns() {
        days.insert(new AttendanceDay(1001, 20260430, "L", "FAMILY"));
        assertEquals(List.of("INSERT INTO ATDAY (ADEMPN, ADDATE, ADTYPE, ADREAS) VALUES (?, ?, ?, ?)"), sent);
        assertEquals(List.of(1001, 20260430, "L", "FAMILY"), values);
    }

    /** ATTENT L89-L91: only type and reason change, by the full key. */
    @Test
    public void anUpdateSetsTypeAndReasonOfOneDay() {
        days.update(new AttendanceDay(1001, 20260430, "W", ""));
        assertEquals(List.of("UPDATE ATDAY SET ADTYPE = ?, ADREAS = ? WHERE ADEMPN = ? AND ADDATE = ?"), sent);
        assertEquals(List.of("W", "", 1001, 20260430), values);
    }

    /** ATTENT L87: by the full key. */
    @Test
    public void aDeleteNamesPersonAndDate() {
        days.delete(new AttendanceDayKey(1001, 20260430));
        assertEquals(List.of("DELETE FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?"), sent);
        assertEquals(List.of(1001, 20260430), values);
    }

    /** A row that is gone is an error, not a silent success. */
    @Test
    public void aChangeThatFindsNoRowIsAnError() {
        changedRows = 0;
        assertThrows(RepositoryException.class, () -> days.update(new AttendanceDay(1, 20260401, "L", "")));
        values.clear();
        assertThrows(RepositoryException.class, () -> days.delete(new AttendanceDayKey(1, 20260401)));
    }

    /** ATTENT-R14 rests on this: each execute is committed by itself, or undone as a whole. */
    @Test
    public void workIsCommittedOrUndone() {
        UnitOfWork unitOfWork = new JdbcUnitOfWork(connection);
        assertEquals("done", unitOfWork.execute(() -> "done"));
        assertEquals(List.of("autoCommit false", "commit", "autoCommit true"), transaction);
        transaction.clear();
        Runnable fails = () -> {
            throw new InjectedFailure();
        };
        assertThrows(InjectedFailure.class, () -> unitOfWork.execute(fails));
        assertEquals(List.of("autoCommit false", "rollback", "autoCommit true"), transaction);
        assertThrows(IllegalStateException.class,
                () -> unitOfWork.execute(() -> unitOfWork.execute(() -> "nested")));
        assertEquals("usable again", "done", unitOfWork.execute(() -> "done"));
    }
}
