package com.workbench.vndlst.support;

import com.workbench.vndlst.model.Vendor;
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
public final class H2Vendors implements AutoCloseable {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final Connection connection;

    private H2Vendors() throws SQLException, IOException {
        connection = DriverManager.getConnection("jdbc:h2:mem:vndlst" + COUNTER.incrementAndGet());
        try (InputStream in = H2Vendors.class.getResourceAsStream("/schema.sql")) {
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

    /** Skips the test when there is no H2 driver, except under CI, where a missing driver is a failure. */
    public static H2Vendors open() {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            if ("true".equals(System.getenv("CI"))) {
                throw new AssertionError("CI must run the database tests, but there is no H2 driver", e);
            }
            Assume.assumeNoException("no H2 driver here", e);
        }
        try {
            return new H2Vendors();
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

    public void add(Vendor vendor) throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO VENDMAST (VMVEND, VMNAME, VMSTAT, VMBAL) VALUES (?, ?, ?, ?)")) {
            insert.setInt(1, vendor.number());
            insert.setString(2, vendor.name());
            insert.setString(3, vendor.status());
            insert.setBigDecimal(4, vendor.balance());
            insert.executeUpdate();
        }
    }

    /** Every row as text, to see that nothing was changed. */
    public List<String> rows() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet row = statement.executeQuery("SELECT * FROM VENDMAST ORDER BY VMVEND")) {
            while (row.next()) {
                rows.add(row.getString(1) + "|" + row.getString(2) + "|" + row.getString(3) + "|" + row.getString(4));
            }
        }
        return rows;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
