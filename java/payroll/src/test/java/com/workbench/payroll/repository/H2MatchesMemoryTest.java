package com.workbench.payroll.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.LedgerAccount;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.service.AuditLogService;
import com.workbench.payroll.service.EmployeeChange;
import com.workbench.payroll.service.EmployeeMaintenanceService;
import com.workbench.payroll.service.LedgerPostingService;
import com.workbench.payroll.service.PayCalculationService;
import com.workbench.payroll.service.PayRegisterService;
import com.workbench.payroll.support.H2Tables;
import com.workbench.payroll.support.MemoryTables;
import com.workbench.payroll.support.PayrollTables;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Test;

/** The same random payrolls, with changes to employees and a second run, on both stores: every row must be equal. */
public class H2MatchesMemoryTest {
    private static final int WEEK = 202651;
    private static final LocalDate JOB_DATE = LocalDate.of(2026, 12, 24);

    @Test
    public void randomPayrollsGiveTheSameRows() {
        for (int seed = 1; seed <= 20; seed++) {
            try (PayrollTables h2 = H2Tables.open(); PayrollTables memory = new MemoryTables()) {
                List<Object> expected = play(memory, seed);
                assertEquals("seed " + seed, expected, play(h2, seed));
            }
        }
    }

    /** Guards the comparison itself: the scenario must really pay, reject, post and log. Needs no database. */
    @Test
    public void theScenarioTouchesEveryTable() {
        MemoryTables memory = new MemoryTables();
        play(memory, 1);
        assertFalse(memory.allPayHistory().isEmpty());
        assertFalse(memory.allLedger().isEmpty());
        assertFalse(memory.allAuditLog().isEmpty());
        List<String> statuses = memory.allTimeCards().stream().map(TimeCard::status).toList();
        assertEquals(true, statuses.contains("P") && statuses.contains("E") && statuses.contains("N"));
    }

    /** Returns everything the scenario produced: screen results, registers and all rows. */
    private static List<Object> play(PayrollTables db, int seed) {
        Random random = new Random(seed);
        List<Object> results = new ArrayList<>();
        db.add(new LedgerAccount(600000, "WAGES", "A"));
        db.add(new LedgerAccount(100000, "BANK", random.nextBoolean() ? "A" : "C"));
        if (random.nextBoolean()) {
            db.add(new LedgerAccount(230000, "TAX PAYABLE", "A"));
        }
        for (int i = 40; i >= 1; i--) {
            if (i % 9 != 0) {
                db.add(new Employee(i, i % 5 == 0 ? "" : "EMPLOYEE " + i, "HR", cents(random, 5000),
                        pick(random, "A", "A", "A", "L", ""), pick(random, "H", "S", "", "X"), cents(random, 9000000)));
            }
            for (int week = WEEK - 1; week <= WEEK + 1; week++) {
                db.add(new TimeCard(i, week, cents(random, 6000), cents(random, 2000), card(random)));
            }
        }
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC);
        EmployeeMaintenanceService maintenance = new EmployeeMaintenanceService(
                db.employees(), new AuditLogService(db.auditLog(), clock, "PAYCLERK"), db.unitOfWork());
        for (int run = 0; run < 2; run++) {
            for (int i = 0; i < 15; i++) {
                BigDecimal rate = cents(random, 5000);
                String status = pick(random, "A", "L", "");
                String department = pick(random, "IT", "", "ABC");
                results.add(maintenance.maintain(random.nextInt(42), shown -> {
                    results.add(shown);
                    return EmployeeChange.save(department, rate, status);
                }));
            }
            new PayCalculationService(db.timeCards(), db.employees(), db.payHistory(), db.unitOfWork()).run(WEEK + run);
            results.add(new PayRegisterService(db.payHistory(), db.employees(), report -> { },
                    new LedgerPostingService(db.accounts(), db.ledger(), JOB_DATE), db.unitOfWork(), JOB_DATE)
                    .run(WEEK));
        }
        results.add(db.allEmployees());
        results.add(db.allTimeCards());
        results.add(db.allPayHistory());
        results.add(db.allLedger());
        results.add(db.allAuditLog());
        return results;
    }

    private static String card(Random random) {
        return pick(random, "A", "A", "A", "N", "P", "E");
    }

    /** Between -limit/10 and limit, in cents. */
    private static BigDecimal cents(Random random, int limit) {
        return BigDecimal.valueOf(random.nextInt(limit + limit / 10) - limit / 10, 2);
    }

    private static String pick(Random random, String... values) {
        return values[random.nextInt(values.length)];
    }
}
