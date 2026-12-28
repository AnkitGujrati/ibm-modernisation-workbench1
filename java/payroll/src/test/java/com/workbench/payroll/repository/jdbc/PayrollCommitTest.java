package com.workbench.payroll.repository.jdbc;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** What the unit of work reports when the database fails after the commit, on a made-up connection. */
public class PayrollCommitTest {
    private final List<String> calls = new ArrayList<>();

    private final Connection connection = (Connection) Proxy.newProxyInstance(
            PayrollCommitTest.class.getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                if (method.getName().equals("getAutoCommit")) {
                    return true;
                }
                String call = method.getName() + (args == null ? "" : " " + args[0]);
                calls.add(call);
                if (call.equals("setAutoCommit true")) {
                    throw new SQLException(call);
                }
                return null;
            });

    /** The commit succeeded, so the rows are saved: reporting a failure would invite a second save. */
    @Test
    public void aFailureAfterTheCommitIsNotReportedAsAFailedSave() {
        assertEquals("saved", new JdbcUnitOfWork(connection).execute(() -> "saved"));
        assertEquals(List.of("setAutoCommit false", "commit", "setAutoCommit true"), calls);
    }
}
