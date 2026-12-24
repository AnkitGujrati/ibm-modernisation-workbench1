package com.workbench.payroll.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.workbench.payroll.model.TimeCardKey;
import com.workbench.payroll.repository.jdbc.JdbcEmployeeRepository;
import com.workbench.payroll.repository.jdbc.JdbcLedgerAccountRepository;
import com.workbench.payroll.repository.jdbc.JdbcPayHistoryRepository;
import com.workbench.payroll.repository.jdbc.JdbcTimeCardRepository;
import com.workbench.payroll.repository.jdbc.SqlDialect;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/**
 * The SQL that the repositories send in the dialect for Db2 for i, caught by a connection that gives every query one
 * made-up row. What each read needs follows from how the RPG opens the file: update files (UF, usage(*update)) lock
 * the record until it is released, input files (IF) read without a lock. This checks the text only; it does not prove
 * that Db2 for i accepts it.
 */
public class Db2SqlTest {
    private static final String LOCK = " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS";
    private static final String NO_WAIT = " WITH UR";

    private final List<String> sent = new ArrayList<>();

    private final Connection connection = fake(Connection.class, (proxy, method, args) -> {
        sent.add((String) args[0]);
        return statement();
    });

    private static PreparedStatement statement() {
        return fake(PreparedStatement.class,
                (proxy, method, args) -> method.getName().equals("executeQuery") ? oneRow() : null);
    }

    private static ResultSet oneRow() {
        int[] rowsRead = {0};
        return fake(ResultSet.class, (proxy, method, args) -> switch (method.getName()) {
            case "next" -> rowsRead[0]++ == 0;
            case "getInt" -> 1;
            case "getBigDecimal" -> new BigDecimal("1.00");
            case "getString" -> "A";
            default -> null;
        });
    }

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(Db2SqlTest.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    /** EMPMNT L6 usage(*update), L26 CHAIN: locked, also when the change is cancelled and nothing is updated. */
    @Test
    public void theEmployeeToChangeIsLockedUntilCommit() {
        new JdbcEmployeeRepository(connection, SqlDialect.DB2_FOR_I).findForUpdate(1);
        assertEquals(1, sent.size());
        assertTrue(sent.get(0), sent.get(0).contains("FROM EMPMAST WHERE EMEMPN = ?"));
        assertTrue(sent.get(0), sent.get(0).endsWith(LOCK));
    }

    /** PAYCALC L2 TIMECARD UF, L10-L11 and L26: the key search does not wait, then the card itself is locked. */
    @Test
    public void everyCardReadIsLockedUntilCommit() {
        TimeCardRepository cards = new JdbcTimeCardRepository(connection, SqlDialect.DB2_FOR_I);
        cards.firstForUpdate();
        cards.nextForUpdate(new TimeCardKey(1, 1));
        assertEquals(4, sent.size());
        for (int i = 0; i < 4; i += 2) {
            assertTrue(sent.get(i), sent.get(i).contains("ORDER BY TCWEEK, TCEMPN"));
            assertTrue(sent.get(i), sent.get(i).endsWith(NO_WAIT));
            assertTrue(sent.get(i + 1), sent.get(i + 1).contains("FROM TIMECARD WHERE TCWEEK = ? AND TCEMPN = ?"));
            assertTrue(sent.get(i + 1), sent.get(i + 1).endsWith(LOCK));
        }
    }

    /** PAYCALC L3, PAYREG L3 (EMPMAST) and GLPOST L3 (GLACCT) are input files: no lock and no waiting. */
    @Test
    public void lookupsDoNotLockOrWait() {
        new JdbcEmployeeRepository(connection, SqlDialect.DB2_FOR_I).find(1);
        new JdbcLedgerAccountRepository(connection, SqlDialect.DB2_FOR_I).find(1);
        assertEquals(2, sent.size());
        for (String sql : sent) {
            assertTrue(sql, sql.endsWith(NO_WAIT));
            assertFalse(sql, sql.contains("FOR UPDATE"));
        }
    }

    /**
     * PAYREG L2, L11, L25 read PAYHIST without a key, so in the order of the relative record number. No WITH UR here:
     * since the approved change of PAYCALC-R13 a pay record can be undone, and one that is undone must not be posted.
     */
    @Test
    public void payHistoryIsReadInArrivalOrderAndOnlyWhenSaved() {
        new JdbcPayHistoryRepository(connection, SqlDialect.DB2_FOR_I).findByWeek(202651);
        assertEquals(1, sent.size());
        String sql = sent.get(0);
        assertTrue(sql, sql.contains("FROM PAYHIST WHERE PYWEEK = ? ORDER BY RRN(PAYHIST) "));
        assertTrue(sql, sql.endsWith(" WITH CS"));
        assertFalse(sql, sql.contains("FOR UPDATE"));
    }
}
