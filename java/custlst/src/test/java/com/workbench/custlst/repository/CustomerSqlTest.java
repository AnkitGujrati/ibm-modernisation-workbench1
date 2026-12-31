package com.workbench.custlst.repository;

import static com.workbench.custlst.support.Customers.customer;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.jdbc.JdbcCustomerRepository;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** The SQL text and the rows of a made-up connection. It does not prove that Db2 for i accepts the SQL. */
public class CustomerSqlTest {
    private static final SQLException FAILURE = new SQLException("made by the test");

    private final List<String> calls = new ArrayList<>();

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(
                Proxy.newProxyInstance(CustomerSqlTest.class.getClassLoader(), new Class<?>[] {type}, handler));
    }

    private static Object column(Customer row, String name) {
        return switch (name) {
            case "CMCUST" -> row.number();
            case "CMNAME" -> row.name();
            case "CMREGN" -> row.region();
            case "CMSTAT" -> row.status();
            case "CMBAL" -> row.balance();
            default -> throw new AssertionError("unexpected column " + name);
        };
    }

    /** Gives the rows in the order of the list; a null in the list is a read that fails. */
    private Connection connection(List<Customer> rows) {
        int[] at = {-1};
        ResultSet result = fake(ResultSet.class, (proxy, method, args) -> {
            if (method.getName().equals("next")) {
                at[0]++;
                if (at[0] < rows.size() && rows.get(at[0]) == null) {
                    throw FAILURE;
                }
                return at[0] < rows.size();
            }
            return method.getName().equals("close") ? null : column(rows.get(at[0]), (String) args[0]);
        });
        return fake(Connection.class, (proxy, method, args) -> {
            calls.add(method.getName() + " " + args[0]);
            return fake(PreparedStatement.class, (p, m, a) -> {
                calls.add(m.getName());
                return m.getName().equals("executeQuery") ? result : null;
            });
        });
    }

    /** CUSTLST L2 opens CUSTML1 for input only: one query, no lock, no commit, no change. */
    @Test
    public void oneQueryWithoutLock() {
        new JdbcCustomerRepository(connection(List.of())).forEach(customer -> { });
        assertEquals(List.of("prepareStatement SELECT CMCUST, CMNAME, CMREGN, CMSTAT, CMBAL FROM CUSTMAST",
                "executeQuery", "close"), calls);
    }

    /** CUSTLST-R02: the rows arrive with digits before letters, and come out in the order of code page 37. */
    @Test
    public void theOrderDoesNotDependOnTheDatabase() {
        Customer none = customer(8, "", "1");
        Customer sign = customer(7, "-A1", "2");
        Customer small = customer(6, "est", "3");
        Customer first = customer(9, "EST", "4");
        Customer second = new Customer(100, "Acme", "EST", "H", new BigDecimal("-0.01"));
        Customer digits = customer(1, "001", "6");
        List<Customer> read = new ArrayList<>();
        new JdbcCustomerRepository(connection(List.of(none, sign, digits, second, first, small))).forEach(read::add);
        assertEquals(List.of(none, sign, small, first, second, digits), read);
    }

    /** CUSTLST-R18: a table that cannot be read is an error, not an empty list. */
    @Test
    public void aFailedReadIsAnError() {
        Connection broken = fake(Connection.class, (proxy, method, args) -> {
            throw FAILURE;
        });
        RepositoryException e = assertThrows(RepositoryException.class,
                () -> new JdbcCustomerRepository(broken).forEach(customer -> { }));
        assertEquals(FAILURE, e.getCause());
    }

    /** CUSTLST-R18: the second row fails, and the first one is not passed on either. */
    @Test
    public void aReadThatFailsHalfwayPassesNothingOn() {
        List<Customer> rows = new ArrayList<>();
        rows.add(customer(1, "EST", "1.00"));
        rows.add(null);
        List<Customer> read = new ArrayList<>();
        assertThrows(RepositoryException.class,
                () -> new JdbcCustomerRepository(connection(rows)).forEach(read::add));
        assertEquals(List.of(), read);
    }
}
