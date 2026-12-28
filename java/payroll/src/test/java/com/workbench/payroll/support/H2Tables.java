package com.workbench.payroll.support;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.repository.AuditLogRepository;
import com.workbench.payroll.repository.EmployeeRepository;
import com.workbench.payroll.repository.LedgerAccountRepository;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import com.workbench.payroll.repository.PayHistoryRepository;
import com.workbench.payroll.repository.TimeCardRepository;
import com.workbench.payroll.repository.UnitOfWork;
import com.workbench.payroll.repository.jdbc.JdbcAuditLogRepository;
import com.workbench.payroll.repository.jdbc.JdbcEmployeeRepository;
import com.workbench.payroll.repository.jdbc.JdbcLedgerAccountRepository;
import com.workbench.payroll.repository.jdbc.JdbcLedgerTransactionRepository;
import com.workbench.payroll.repository.jdbc.JdbcPayHistoryRepository;
import com.workbench.payroll.repository.jdbc.JdbcTimeCardRepository;
import com.workbench.payroll.repository.jdbc.JdbcUnitOfWork;
import com.workbench.payroll.repository.jdbc.SqlDialect;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Assume;

/**
 * A new H2 database per test, made from schema.sql. The code under test has its own connection; the test fills and
 * reads the tables through a second one, "the other job", so it only ever sees what was really committed.
 */
public class H2Tables implements PayrollTables {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    private interface Reader<R> {
        R read(ResultSet row) throws SQLException;
    }

    private final Connection underTest;
    private final Connection otherJob;

    private H2Tables() throws SQLException, IOException {
        String url = "jdbc:h2:mem:payroll" + COUNTER.incrementAndGet() + ";LOCK_TIMEOUT=200";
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

    @Override public EmployeeRepository employees() { return new JdbcEmployeeRepository(underTest, SqlDialect.H2); }

    @Override public TimeCardRepository timeCards() { return new JdbcTimeCardRepository(underTest, SqlDialect.H2); }

    @Override public PayHistoryRepository payHistory() {
        return new JdbcPayHistoryRepository(underTest, SqlDialect.H2);
    }

    @Override public LedgerAccountRepository accounts() { return new JdbcLedgerAccountRepository(underTest, SqlDialect.H2); }

    @Override public LedgerTransactionRepository ledger() { return new JdbcLedgerTransactionRepository(underTest); }

    @Override public AuditLogRepository auditLog() { return new JdbcAuditLogRepository(underTest); }

    @Override public UnitOfWork unitOfWork() { return new JdbcUnitOfWork(underTest); }

    @Override public void add(Employee e) {
        insert("EMPMAST", e.number(), e.name(), e.department(), e.hourlyRate(), e.status(), e.type(),
                e.yearlySalary());
    }

    @Override public void add(TimeCard c) {
        insert("TIMECARD", c.employeeNumber(), c.week(), c.normalHours(), c.overtimeHours(), c.status());
    }

    @Override public void add(PayRecord p) {
        insert("PAYHIST", p.employeeNumber(), p.week(), p.gross(), p.tax(), p.net());
    }

    @Override public void add(LedgerAccount a) { insert("GLACCT", a.number(), a.name(), a.status()); }

    @Override public List<Employee> allEmployees() {
        return list("EMPMAST", "EMEMPN", r -> new Employee(r.getInt(1), r.getString(2), r.getString(3),
                r.getBigDecimal(4), r.getString(5), r.getString(6), r.getBigDecimal(7)));
    }

    @Override public List<TimeCard> allTimeCards() {
        return list("TIMECARD", "TCWEEK, TCEMPN", r -> new TimeCard(r.getInt(1), r.getInt(2), r.getBigDecimal(3),
                r.getBigDecimal(4), r.getString(5)));
    }

    @Override public List<PayRecord> allPayHistory() {
        return list("PAYHIST", "_ROWID_", r -> new PayRecord(r.getInt(1), r.getInt(2), r.getBigDecimal(3),
                r.getBigDecimal(4), r.getBigDecimal(5)));
    }

    /** GTDATE is stored as the number yyyymmdd (GLTRAN.pf, 8P 0); it is taken apart here without the main code. */
    @Override public List<LedgerTransaction> allLedger() {
        return list("GLTRAN", "_ROWID_", r -> new LedgerTransaction(r.getInt(1),
                LocalDate.of(r.getInt(2) / 10000, r.getInt(2) / 100 % 100, r.getInt(2) % 100), r.getBigDecimal(3),
                r.getString(4), r.getInt(5)));
    }

    @Override public List<AuditRecord> allAuditLog() {
        return list("AUDITLOG", "_ROWID_", r -> new AuditRecord(r.getInt(1), r.getBigDecimal(2), r.getBigDecimal(3),
                r.getDate(4).toLocalDate(), r.getString(5), r.getString(6)));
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
