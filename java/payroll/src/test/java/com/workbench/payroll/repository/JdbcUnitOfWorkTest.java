package com.workbench.payroll.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import com.workbench.payroll.repository.jdbc.JdbcUnitOfWork;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** "Both or neither" (PAYCALC-R13, EMPMNT-R09, PAYREG-R11) as calls on a connection. Needs no database. */
public class JdbcUnitOfWorkTest {
    private final List<String> calls = new ArrayList<>();
    private final List<String> failing = new ArrayList<>();
    private final Connection connection = (Connection) Proxy.newProxyInstance(
            getClass().getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                if (method.getName().equals("getAutoCommit")) {
                    return true;
                }
                String call = method.getName() + (args == null ? "" : " " + args[0]);
                calls.add(call);
                if (failing.contains(call)) {
                    throw new SQLException(call);
                }
                return null;
            });
    private final UnitOfWork unitOfWork = new JdbcUnitOfWork(connection);

    private void work() {
        calls.add("work");
    }

    @Test
    public void commitsOnceAfterTheWork() {
        unitOfWork.execute(this::work);
        assertEquals(List.of("setAutoCommit false", "work", "commit", "setAutoCommit true"), calls);
    }

    @Test
    public void rollsBackAndPassesTheErrorOn() {
        RuntimeException error = new RuntimeException("work failed");
        Runnable failingWork = () -> {
            work();
            throw error;
        };
        assertSame(error, assertThrows(RuntimeException.class, () -> unitOfWork.execute(failingWork)));
        assertEquals(List.of("setAutoCommit false", "work", "rollback", "setAutoCommit true"), calls);
    }

    @Test
    public void aFailedCommitIsRolledBackAndReported() {
        failing.add("commit");
        assertThrows(RepositoryException.class, () -> unitOfWork.execute(this::work));
        assertEquals(List.of("setAutoCommit false", "work", "commit", "rollback", "setAutoCommit true"), calls);
    }

    /** Turning auto-commit on would save the half-done work, so that must not happen when the rollback failed. */
    @Test
    public void aFailedRollbackNeverSavesTheWork() {
        failing.add("rollback");
        Runnable failingWork = () -> {
            throw new IllegalArgumentException("work failed");
        };
        assertThrows(IllegalArgumentException.class, () -> unitOfWork.execute(failingWork));
        assertEquals(List.of("setAutoCommit false", "rollback"), calls);
    }

    @Test
    public void aUnitOfWorkCannotBeStartedInsideAnother() {
        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(() -> unitOfWork.execute(this::work)));
        assertEquals(List.of("setAutoCommit false", "rollback", "setAutoCommit true"), calls);
    }
}
