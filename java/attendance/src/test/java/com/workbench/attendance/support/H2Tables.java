package com.workbench.attendance.support;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.AttendanceDayRepository;
import com.workbench.attendance.repository.PersonRepository;
import com.workbench.attendance.repository.UnitOfWork;
import com.workbench.attendance.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attendance.repository.jdbc.JdbcPersonRepository;
import com.workbench.attendance.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attendance.repository.jdbc.SqlDialect;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assume;

/**
 * A new H2 database per test, made from schema.sql. The code under test has its own connection; the test fills and
 * reads the tables through a second one, "the other job", so it only ever sees what was really committed.
 */
public class H2Tables implements AttendanceTables {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private interface Reader<R> {
        R read(ResultSet row) throws SQLException;
    }

    private final Connection underTest;
    private final Connection otherJob;

    private H2Tables() throws SQLException, IOException {
        String url = "jdbc:h2:mem:attendance" + COUNTER.incrementAndGet() + ";LOCK_TIMEOUT=200";
        underTest = DriverManager.getConnection(url);
        otherJob = DriverManager.getConnection(url);
        for (String statement : schema().split(";")) {
            if (!statement.isBlank()) {
                execute(statement);
            }
        }
    }

    /** Skips the test when there is no H2 driver, except under CI, where a missing driver is a failure. */
    public static H2Tables open() {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            if ("true".equals(System.getenv("CI"))) {
                throw new AssertionError("CI must run the database tests, but there is no H2 driver", e);
            }
            Assume.assumeNoException("no H2 driver here", e);
        }
        try {
            return new H2Tables();
        } catch (SQLException | IOException e) {
            throw new AssertionError("The test database could not be made", e);
        }
    }

    private static String schema() throws IOException {
        try (InputStream in = H2Tables.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql is not on the class path");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)--.*$", "");
        }
    }

    public Connection otherJob() {
        return otherJob;
    }

    /** Runs a statement as the other job. */
    public int execute(String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = otherJob.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            return statement.executeUpdate();
        }
    }

    private void insert(String table, Object... values) {
        try {
            execute("INSERT INTO " + table + " VALUES (?" + ", ?".repeat(values.length - 1) + ")", values);
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
    }

    private <R> List<R> list(String table, String order, Reader<R> reader) {
        try (PreparedStatement statement = otherJob.prepareStatement(
                "SELECT * FROM " + table + " ORDER BY " + order); ResultSet result = statement.executeQuery()) {
            List<R> rows = new ArrayList<>();
            while (result.next()) {
                rows.add(reader.read(result));
            }
            return rows;
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
    }

    @Override public PersonRepository people() { return new JdbcPersonRepository(underTest, SqlDialect.H2); }

    @Override public AttendanceDayRepository days() {
        return new JdbcAttendanceDayRepository(underTest, SqlDialect.H2);
    }

    @Override public UnitOfWork unitOfWork() { return new JdbcUnitOfWork(underTest); }

    @Override public void add(Person p) { insert("ATEMP", p.number(), p.name(), p.department()); }

    @Override public void add(AttendanceDay d) {
        insert("ATDAY", d.employeeNumber(), d.date(), d.type(), d.reason());
    }

    @Override public List<Person> allPeople() {
        return list("ATEMP", "AEEMPN", r -> new Person(r.getInt(1), r.getString(2), r.getString(3)));
    }

    @Override public List<AttendanceDay> allDays() {
        return list("ATDAY", "ADEMPN, ADDATE",
                r -> new AttendanceDay(r.getInt(1), r.getInt(2), r.getString(3), r.getString(4)));
    }

    @Override public void close() {
        try (Connection first = underTest; Connection second = otherJob) {
            if (!first.getAutoCommit()) {
                first.rollback();
            }
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
    }
}
