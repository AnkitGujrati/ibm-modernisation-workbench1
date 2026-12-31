package com.workbench.custlst.support;

import com.workbench.custlst.model.Customer;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assume;

/** A new H2 database per test, made from schema.sql. */
public final class H2Customers implements AutoCloseable {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final Connection connection;

    private H2Customers(String textOrder) throws SQLException, IOException {
        connection = DriverManager.getConnection("jdbc:h2:mem:custlst" + COUNTER.incrementAndGet());
        execute("SET COLLATION " + textOrder);
        try (InputStream in = H2Customers.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql is not on the class path");
            }
            String schema = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)--.*$", "");
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) {
                    execute(sql);
                }
            }
        }
    }

    /**
     * Skips the test when there is no H2 driver, except under CI, where a missing driver is a failure.
     *
     * @param textOrder how the database sorts text: OFF is by character code, ENGLISH as in a dictionary
     */
    public static H2Customers open(String textOrder) {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            if ("true".equals(System.getenv("CI"))) {
                throw new AssertionError("CI must run the database tests, but there is no H2 driver", e);
            }
            Assume.assumeNoException("no H2 driver here", e);
        }
        try {
            return new H2Customers(textOrder);
        } catch (SQLException | IOException e) {
            throw new AssertionError("The test database could not be made", e);
        }
    }

    public Connection connection() {
        return connection;
    }

    public void execute(String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    /** The columns that the listing does not print get values that would show if they were mixed up. */
    public void add(Customer customer) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO CUSTMAST (CMCUST, CMNAME, CMTYPE, "
                + "CMSTAT, CMCRLM, CMBAL, CMREGN, CMTERM, CMSLSP, CMCHGD) "
                + "VALUES (?, ?, 'T', ?, 77777.77, ?, ?, 30, 88888, DATE '2026-12-01')")) {
            insert.setInt(1, customer.number());
            insert.setString(2, customer.name());
            insert.setString(3, customer.status());
            insert.setBigDecimal(4, customer.balance());
            insert.setString(5, customer.region());
            insert.executeUpdate();
        }
    }

    /** One text per row: every column of the query. */
    public List<String> query(String sql) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement(); ResultSet row = statement.executeQuery(sql)) {
            while (row.next()) {
                List<String> values = new ArrayList<>();
                for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                    values.add(row.getString(i).stripTrailing());
                }
                rows.add(String.join("|", values));
            }
        }
        return rows;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
