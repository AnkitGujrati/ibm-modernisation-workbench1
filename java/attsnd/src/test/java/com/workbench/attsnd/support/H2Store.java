package com.workbench.attsnd.support;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import com.workbench.attsnd.repository.OutboxRepository;
import com.workbench.attsnd.repository.RunGuard;
import com.workbench.attsnd.repository.SentDayRepository;
import com.workbench.attsnd.repository.UnitOfWork;
import com.workbench.attsnd.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attsnd.repository.jdbc.JdbcOutboxRepository;
import com.workbench.attsnd.repository.jdbc.JdbcRunGuard;
import com.workbench.attsnd.repository.jdbc.JdbcSentDayRepository;
import com.workbench.attsnd.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attsnd.repository.jdbc.SqlDialect;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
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
import javax.sql.DataSource;
import org.junit.Assume;

/**
 * A new H2 database per test, made from schema.sql. The code under test has its own connection; the test fills and
 * reads the tables through a second one, "the other user", so it only sees what was really committed.
 */
public class H2Store implements Store {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private final String url;
    private final Connection underTest;
    private final Connection otherUser;

    private H2Store() throws SQLException, IOException {
        url = "jdbc:h2:mem:attsnd" + COUNTER.incrementAndGet() + ";LOCK_TIMEOUT=200";
        underTest = connect();
        otherUser = connect();
        for (String statement : schema().split(";")) {
            if (!statement.isBlank()) {
                execute(statement);
            }
        }
    }

    /** Skips the test when there is no H2 driver, except under CI, where a missing driver is a failure. */
    public static H2Store open() {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            if ("true".equals(System.getenv("CI"))) {
                throw new AssertionError("CI must run the database tests, but there is no H2 driver", e);
            }
            Assume.assumeNoException("no H2 driver here", e);
        }
        try {
            return new H2Store();
        } catch (SQLException | IOException e) {
            throw new AssertionError("The test database could not be made", e);
        }
    }

    private static String schema() throws IOException {
        try (InputStream in = H2Store.class.getResourceAsStream("/schema.sql")) {
            if (in == null) {
                throw new IOException("schema.sql is not on the class path");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)--.*$", "");
        }
    }

    /** One more connection to the same database. */
    public Connection connect() throws SQLException {
        return DriverManager.getConnection(url);
    }

    public Connection underTest() {
        return underTest;
    }

    public Connection otherUser() {
        return otherUser;
    }

    /** Runs a statement as the other user. */
    public int execute(String sql, Object... values) {
        try (PreparedStatement statement = otherUser.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) {
                statement.setObject(i + 1, values[i]);
            }
            return statement.executeUpdate();
        } catch (SQLException e) {
            throw new AssertionError(sql, e);
        }
    }

    /** Reads as the other user: the columns of each row with a bar in between, without blanks at the end. */
    public List<String> query(String sql) {
        try (PreparedStatement statement = otherUser.prepareStatement(sql); ResultSet row = statement.executeQuery()) {
            List<String> rows = new ArrayList<>();
            while (row.next()) {
                List<String> values = new ArrayList<>();
                for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                    values.add(row.getString(i).replaceAll(" +\\z", ""));
                }
                rows.add(String.join("|", values));
            }
            return rows;
        } catch (SQLException e) {
            throw new AssertionError(sql, e);
        }
    }

    @Override public AttendanceDayRepository days() {
        return new JdbcAttendanceDayRepository(underTest, SqlDialect.H2);
    }

    @Override public SentDayRepository sentDays() { return new JdbcSentDayRepository(underTest, SqlDialect.H2); }

    @Override public OutboxRepository outbox() { return new JdbcOutboxRepository(underTest, SqlDialect.H2); }

    @Override public UnitOfWork unitOfWork() { return new JdbcUnitOfWork(underTest); }

    /** Every run takes its lock on a new connection. */
    @Override public RunGuard runGuard() {
        return runGuard(this::connect);
    }

    /** Opens a connection. */
    public interface Connector {
        Connection connect() throws SQLException;
    }

    public RunGuard runGuard(Connector connector) {
        DataSource database = (DataSource) Proxy.newProxyInstance(H2Store.class.getClassLoader(),
                new Class<?>[] {DataSource.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getConnection") && args == null) {
                        return connector.connect();
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        return new JdbcRunGuard(database, SqlDialect.H2);
    }

    /** Whether somebody else gets the lock on ATRUN now, without waiting longer than 10 milliseconds. */
    public boolean isLockFree() {
        try (Connection other = connect(); Statement statement = other.createStatement()) {
            statement.execute("SET LOCK_TIMEOUT 10");
            other.setAutoCommit(false);
            try (ResultSet row = statement.executeQuery("SELECT ARPGM FROM ATRUN FOR UPDATE")) {
                return row.next();
            } catch (SQLException e) {
                if ("HYT00".equals(e.getSQLState())) {
                    return false;
                }
                throw e;
            } finally {
                other.rollback();
            }
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
    }

    @Override public void enter(AttendanceDay d) {
        if (execute("UPDATE ATDAY SET ADTYPE = ?, ADREAS = ? WHERE ADEMPN = ? AND ADDATE = ?", d.type(), d.reason(),
                d.employeeNumber(), d.date()) == 0) {
            execute("INSERT INTO ATDAY (ADEMPN, ADDATE, ADTYPE, ADREAS) VALUES (?, ?, ?, ?)", d.employeeNumber(),
                    d.date(), d.type(), d.reason());
        }
    }

    @Override public void delete(int employee, int date) {
        if (execute("DELETE FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?", employee, date) != 1) {
            throw new AssertionError("no day " + employee + " " + date);
        }
    }

    @Override public void add(SentDay d) {
        execute("INSERT INTO ATSENT (ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?)", d.employeeNumber(), d.date(), d.type(), d.reason(), d.status(),
                d.messageCount(), d.lastSent());
    }

    private static int number(String text) {
        return Integer.parseInt(text);
    }

    @Override public List<AttendanceDay> allDays() {
        return query("SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY ORDER BY ADEMPN, ADDATE").stream()
                .map(r -> r.split("\\|", -1))
                .map(v -> new AttendanceDay(number(v[0]), number(v[1]), v[2], v[3])).toList();
    }

    @Override public List<SentDay> allSentDays() {
        return query("SELECT ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST FROM ATSENT"
                + " ORDER BY ASEMPN, ASDATE").stream().map(r -> r.split("\\|", -1))
                .map(v -> new SentDay(number(v[0]), number(v[1]), v[2], v[3], v[4], number(v[5]), number(v[6])))
                .toList();
    }

    @Override public List<OutboxMessage> allMessages() {
        return query("SELECT AOSEQ, AOEMPN, AODATE, AOCNT, AOSENT, AOTEXT FROM ATOUT ORDER BY AOSEQ").stream()
                .map(r -> r.split("\\|", -1))
                .map(v -> new OutboxMessage(Long.parseLong(v[0]), number(v[1]), number(v[2]), number(v[3]), v[5],
                        Long.parseLong(v[4]))).toList();
    }

    @Override public void close() {
        try (Connection first = underTest; Connection second = otherUser) {
            if (!first.getAutoCommit()) {
                first.rollback();
            }
            if (!second.getAutoCommit()) {
                second.rollback();
            }
        } catch (SQLException e) {
            throw new AssertionError(e);
        }
    }
}
