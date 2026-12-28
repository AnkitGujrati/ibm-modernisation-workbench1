package com.workbench.payroll.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.model.TimeCardKey;
import com.workbench.payroll.repository.jdbc.JdbcAuditLogRepository;
import com.workbench.payroll.repository.jdbc.JdbcEmployeeRepository;
import com.workbench.payroll.repository.jdbc.JdbcUnitOfWork;
import com.workbench.payroll.repository.jdbc.SqlDialect;
import com.workbench.payroll.service.AuditLogService;
import com.workbench.payroll.service.EmployeeChange;
import com.workbench.payroll.service.EmployeeMaintenanceResult;
import com.workbench.payroll.service.EmployeeMaintenanceService;
import com.workbench.payroll.service.LedgerPostingService;
import com.workbench.payroll.service.PayCalculationService;
import com.workbench.payroll.service.PayRegisterService;
import com.workbench.payroll.support.H2Tables;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** What only a real database shows: record locks, and updates that the database itself refuses. */
public class H2LockingAndFailureTest {
    private static final int WEEK = 202651;
    private static final LocalDate JOB_DATE = LocalDate.of(2026, 12, 24);
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal TEN = new BigDecimal("10.00");
    private static final BigDecimal ELEVEN = new BigDecimal("11.00");

    private H2Tables db;

    @Before
    public void openTables() {
        db = H2Tables.open();
        for (int i = 1; i <= 3; i++) {
            db.add(new Employee(i, "EMPLOYEE " + i, "HR", TEN, "A", "H", ZERO));
        }
    }

    @After
    public void closeTables() {
        if (db != null) {
            db.close();
        }
    }

    private EmployeeMaintenanceService maintenance() {
        return new EmployeeMaintenanceService(db.employees(),
                new AuditLogService(db.auditLog(), Clock.systemDefaultZone(), "PAYCLERK"), db.unitOfWork());
    }

    /** The same service for a second user, who has a connection of his own. */
    private EmployeeMaintenanceService secondUser() {
        return new EmployeeMaintenanceService(new JdbcEmployeeRepository(db.otherJob(), SqlDialect.H2),
                new AuditLogService(new JdbcAuditLogRepository(db.otherJob()), Clock.systemDefaultZone(), "SECOND"),
                new JdbcUnitOfWork(db.otherJob()));
    }

    private void calculate(TimeCardRepository timeCards) {
        new PayCalculationService(timeCards, db.employees(), db.payHistory(), db.unitOfWork()).run(WEEK);
    }

    private boolean otherJobCanUpdate(String table, String column, String key, Object... keyValues) {
        try {
            // Sets the column to itself, so a free row stays the same.
            return db.execute("UPDATE " + table + " SET " + column + " = " + column + " WHERE " + key, keyValues) == 1;
        } catch (SQLException lockTimeout) {
            return false;
        }
    }

    private boolean employeeIsFree(int number) {
        return otherJobCanUpdate("EMPMAST", "EMDEPT", "EMEMPN = ?", number);
    }

    private boolean cardIsFree(TimeCard card) {
        return otherJobCanUpdate("TIMECARD", "TCHRS", "TCWEEK = ? AND TCEMPN = ?", card.week(),
                card.employeeNumber());
    }

    /** EMPMNT-R10: CHAIN (L26) locks the employee while EMPDTL is shown (L37); others are free. */
    @Test
    public void theEmployeeIsReservedWhileTheChangeScreenIsOpen() {
        List<Boolean> free = new ArrayList<>();
        maintenance().maintain(1, shown -> {
            free.add(employeeIsFree(1));
            free.add(employeeIsFree(2));
            return EmployeeChange.save("IT", ELEVEN, "A");
        });
        assertEquals(List.of(false, true), free);
        assertEquals(true, employeeIsFree(1));
    }

    /** EMPMNT-R10: L39 and L46 release the record after a cancel and after a refusal. */
    @Test
    public void theEmployeeIsReleasedAfterCancelExitAndRefusal() {
        maintenance().maintain(1, shown -> EmployeeChange.cancel());
        assertEquals(true, employeeIsFree(1));
        maintenance().maintain(1, shown -> EmployeeChange.exit());
        assertEquals(true, employeeIsFree(1));
        assertEquals(EmployeeMaintenanceResult.RAISE_TOO_HIGH,
                maintenance().maintain(1, shown -> EmployeeChange.save("HR", new BigDecimal("12.01"), "A")));
        assertEquals(true, employeeIsFree(1));
    }

    /** EMPMNT-R10: no error handling around CHAIN, so a record held by another job is an error for the user. */
    @Test
    public void anEmployeeHeldByAnotherJobIsAnError() throws SQLException {
        db.otherJob().setAutoCommit(false);
        db.execute("UPDATE EMPMAST SET EMDEPT = 'XX' WHERE EMEMPN = 1");
        assertThrows(RepositoryException.class,
                () -> maintenance().maintain(1, shown -> EmployeeChange.save("IT", TEN, "A")));
        db.otherJob().rollback();
        db.otherJob().setAutoCommit(true);
        assertEquals("HR", db.allEmployees().get(0).department());
    }

    /**
     * EMPMNT-R10: while user 1 has the change screen open (L37), CHAIN (L26) of user 2 waits and then fails; his
     * screen never opens. Afterwards he sees the values of user 1: the limit is 12.00 * 1.20 = 14.40, so 14.40 is
     * accepted, which it would not be from the old 10.00.
     */
    @Test
    public void aSecondUserCannotOverwriteTheFirst() {
        List<String> secondScreens = new ArrayList<>();
        EmployeeMaintenanceResult first = maintenance().maintain(1, shown -> {
            assertThrows(RepositoryException.class, () -> secondUser().maintain(1, seen -> {
                secondScreens.add("opened");
                return EmployeeChange.save("XX", ELEVEN, "L");
            }));
            return EmployeeChange.save("IT", new BigDecimal("12.00"), "A");
        });
        assertEquals(EmployeeMaintenanceResult.UPDATED, first);
        assertEquals(List.of(), secondScreens);
        assertEquals(new Employee(1, "EMPLOYEE 1", "IT", new BigDecimal("12.00"), "A", "H", ZERO),
                db.allEmployees().get(0));
        assertEquals(List.of("PAYCLERK"), db.allAuditLog().stream().map(AuditRecord::user).toList());

        List<BigDecimal> seenRates = new ArrayList<>();
        assertEquals(EmployeeMaintenanceResult.UPDATED, secondUser().maintain(1, seen -> {
            seenRates.add(seen.hourlyRate());
            return EmployeeChange.save(seen.department(), new BigDecimal("14.40"), seen.status());
        }));
        assertEquals(List.of(new BigDecimal("12.00")), seenRates);
        assertEquals(List.of("PAYCLERK", "SECOND"), db.allAuditLog().stream().map(AuditRecord::user).toList());
    }

    /**
     * PAYCALC L3 opens EMPMAST for input only (IF), so an open change screen does not hold up the pay run. The new
     * rate is not written yet: 10 hours at the old 10.00 = 100.00.
     */
    @Test
    public void payrollDoesNotWaitForAnOpenChangeScreen() {
        db.add(new TimeCard(1, WEEK, TEN, ZERO, "A"));
        secondUser().maintain(1, shown -> {
            calculate(db.timeCards());
            return EmployeeChange.save("HR", ELEVEN, "A");
        });
        BigDecimal hundred = new BigDecimal("100.00");
        assertEquals(List.of(new PayRecord(1, WEEK, hundred, ZERO, hundred)), db.allPayHistory());
        assertEquals(ELEVEN, db.allEmployees().get(0).hourlyRate());
    }

    /** PAYCALC-R14: each READ (L11, L26) of the update file locks the card, also one that is not paid. */
    @Test
    public void everyCardIsReservedWhileItIsReadAndReleasedAfterwards() {
        db.add(new TimeCard(1, WEEK - 1, TEN, ZERO, "A"));
        db.add(new TimeCard(1, WEEK, TEN, ZERO, "N"));
        db.add(new TimeCard(2, WEEK, TEN, ZERO, "A"));
        TimeCardRepository real = db.timeCards();
        List<Boolean> freeWhenRead = new ArrayList<>();
        List<Boolean> previousFree = new ArrayList<>();
        calculate(new TimeCardRepository() {
            private TimeCard previous;

            private Optional<TimeCard> look(Optional<TimeCard> card) {
                card.ifPresent(c -> freeWhenRead.add(cardIsFree(c)));
                if (previous != null) {
                    previousFree.add(cardIsFree(previous));
                }
                previous = card.orElse(null);
                return card;
            }

            @Override public Optional<TimeCard> firstForUpdate() { return look(real.firstForUpdate()); }

            @Override public Optional<TimeCard> nextForUpdate(TimeCardKey key) {
                return look(real.nextForUpdate(key));
            }

            @Override public void update(TimeCard card) { real.update(card); }
        });
        assertEquals(List.of(false, false, false), freeWhenRead);
        assertEquals(List.of(true, true, true), previousFree);
    }

    /** PAYCALC-R14: a card held by another job stops the run; the card before it stays saved. */
    @Test
    public void aCardHeldByAnotherJobStopsTheRun() throws SQLException {
        db.add(new TimeCard(1, WEEK, TEN, ZERO, "A"));
        db.add(new TimeCard(2, WEEK, TEN, ZERO, "A"));
        db.otherJob().setAutoCommit(false);
        db.execute("UPDATE TIMECARD SET TCSTAT = 'N' WHERE TCEMPN = 2");
        assertThrows(RepositoryException.class, () -> calculate(db.timeCards()));
        db.otherJob().rollback();
        db.otherJob().setAutoCommit(true);

        assertEquals(List.of("P", "A"), db.allTimeCards().stream().map(TimeCard::status).toList());
        assertEquals(1, db.allPayHistory().size());
    }

    /** PAYCALC-R13, changed: the database refuses the card update of employee 2 after its pay record was written. */
    @Test
    public void aCardUpdateRefusedByTheDatabaseTakesThePayRecordBack() throws SQLException {
        for (int i = 1; i <= 3; i++) {
            db.add(new TimeCard(i, WEEK, TEN, ZERO, "A"));
        }
        db.execute("ALTER TABLE TIMECARD ADD CONSTRAINT STOP2 CHECK (TCEMPN <> 2 OR TCSTAT = 'A')");
        assertThrows(RepositoryException.class, () -> calculate(db.timeCards()));

        assertEquals(List.of(1), db.allPayHistory().stream().map(PayRecord::employeeNumber).toList());
        assertEquals(List.of("P", "A", "A"), db.allTimeCards().stream().map(TimeCard::status).toList());
    }

    /** EMPMNT-R09, changed: the database refuses the audit record after the employee was updated. */
    @Test
    public void anAuditRecordRefusedByTheDatabaseTakesTheNewRateBack() throws SQLException {
        db.execute("ALTER TABLE AUDITLOG ADD CONSTRAINT STOP1 CHECK (ALCUST <> 1)");
        assertThrows(RepositoryException.class,
                () -> maintenance().maintain(1, shown -> EmployeeChange.save("IT", ELEVEN, "L")));

        assertEquals(new Employee(1, "EMPLOYEE 1", "HR", TEN, "A", "H", ZERO), db.allEmployees().get(0));
        assertEquals(List.of(), db.allAuditLog());
    }

    /** PAYREG-R11, changed: the database refuses the third posting after two were written. */
    @Test
    public void aPostingRefusedByTheDatabaseTakesTheOthersBack() throws SQLException {
        for (int account : new int[] {600000, 230000, 100000}) {
            db.add(new LedgerAccount(account, "ACCOUNT", "A"));
        }
        db.add(new PayRecord(1, WEEK, new BigDecimal("400.00"), new BigDecimal("20.00"), new BigDecimal("380.00")));
        db.execute("ALTER TABLE GLTRAN ADD CONSTRAINT NOBANK CHECK (GTACCT <> 100000)");
        PayRegisterService register = new PayRegisterService(db.payHistory(), db.employees(), report -> { },
                new LedgerPostingService(db.accounts(), db.ledger(), JOB_DATE), db.unitOfWork(), JOB_DATE);
        assertThrows(RepositoryException.class, () -> register.run(WEEK));

        assertEquals(List.of(), db.allLedger());
    }
}
