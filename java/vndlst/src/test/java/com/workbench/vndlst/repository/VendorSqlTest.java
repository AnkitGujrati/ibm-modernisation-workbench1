package com.workbench.vndlst.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.vndlst.repository.jdbc.JdbcVendorRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** The SQL text, caught by a made-up connection. It does not prove that Db2 for i accepts it. */
public class VendorSqlTest {
    private final List<String> calls = new ArrayList<>();

    private final Connection connection = fake(Connection.class, (proxy, method, args) -> {
        calls.add(method.getName() + " " + args[0]);
        return fake(PreparedStatement.class, (p, m, a) -> {
            calls.add(m.getName());
            return m.getName().equals("executeQuery")
                    ? fake(ResultSet.class, (r, n, b) -> n.getName().equals("next") ? false : null) : null;
        });
    });

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(VendorSqlTest.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    /** VNDLST L2 opens VENDMAST for input only and reads it by key: one query, no lock, no commit, no change. */
    @Test
    public void oneQueryInOrderOfTheKeyWithoutLock() {
        new JdbcVendorRepository(connection).forEach(vendor -> { });
        assertEquals(List.of("prepareStatement SELECT VMVEND, VMNAME, VMSTAT, VMBAL FROM VENDMAST ORDER BY VMVEND",
                "executeQuery", "close"), calls);
    }

    /** VNDLST-R14: a table that cannot be read is an error, not an empty list. */
    @Test
    public void aFailedReadIsAnError() {
        SQLException cause = new SQLException("no table");
        Connection broken = fake(Connection.class, (proxy, method, args) -> {
            throw cause;
        });
        RepositoryException e = assertThrows(RepositoryException.class,
                () -> new JdbcVendorRepository(broken).forEach(vendor -> { }));
        assertEquals(cause, e.getCause());
    }
}
