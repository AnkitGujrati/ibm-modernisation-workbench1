package com.workbench.payroll;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.model.Employee;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import com.workbench.payroll.repository.TimeCardRepository;
import com.workbench.payroll.service.AuditLogService;
import com.workbench.payroll.service.EmployeeChange;
import com.workbench.payroll.service.EmployeeMaintenanceService;
import com.workbench.payroll.service.LedgerPostingService;
import com.workbench.payroll.service.PayCalculationService;
import com.workbench.payroll.service.PayRegisterLine;
import com.workbench.payroll.service.PayRegisterReport;
import com.workbench.payroll.service.PayRegisterService;
import com.workbench.payroll.service.PayRegisterTotals;
import com.workbench.payroll.support.EveryStore;
import com.workbench.payroll.support.InjectedFailure;
import com.workbench.payroll.support.InjectedFailure.Moment;
import com.workbench.payroll.support.ScriptedScreens;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

/** The whole set: EMPMNT, then PAYCALC, then PAYREG, as MAINMNU options 4 and 10 run them. */
public class PayrollFlowTest extends EveryStore {
    /** AUDLOGR uses the current date, GLPOST the job date; here the job started before midnight. */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 25);

    @Before
    public void fillTables() {
        openAccounts();
        db.add(new Employee(1, "ANNA", "HR", dec("22.00"), "A", "H", dec("0.00")));
        db.add(new Employee(2, "BEN", "IT", dec("0.00"), "A", "S", dec("52000.26")));
        db.add(new Employee(3, "CARA", "IT", dec("10.00"), "A", "H", dec("0.00")));
        db.add(new Employee(4, "DAN", "HR", dec("7.50"), "A", "H", dec("0.00")));
        db.add(card(5, WEEK, "40.00", "0.00", "A")); // no such employee
        db.add(card(4, WEEK, "37.50", "0.00", "A"));
        db.add(card(3, WEEK, "40.00", "0.00", "A"));
        db.add(card(2, WEEK, "0.00", "0.00", "A"));
        db.add(card(1, WEEK, "40.00", "5.00", "A"));
        db.add(card(1, WEEK - 1, "40.00", "0.00", "P"));
        db.add(card(4, WEEK + 1, "40.00", "0.00", "A"));
    }

    private void maintainEmployees() {
        // Anna 22.00 -> 25.00 (limit 26.40). Cara's status goes to L, which is not logged.
        ScriptedScreens user = new ScriptedScreens()
                .employee(1).answer(EmployeeChange.save("HR", dec("25.00"), "A"))
                .employee(3).answer(EmployeeChange.save("IT", dec("10.00"), "L"))
                .f3();
        Clock clock = Clock.fixed(Instant.parse("2026-12-25T00:05:00Z"), ZoneOffset.UTC);
        new EmployeeMaintenanceService(db.employees(), new AuditLogService(db.auditLog(), clock, "PAYCLERK"),
                db.unitOfWork()).run(user);
        assertEquals(List.of("", "Employee updated", "Employee updated"), user.messages);
    }

    private void calculate(TimeCardRepository timeCards) {
        new PayCalculationService(timeCards, db.employees(), db.payHistory(), db.unitOfWork()).run(WEEK);
    }

    private PayRegisterReport register(LedgerTransactionRepository ledger) {
        return new PayRegisterService(db.payHistory(), db.employees(), report -> { },
                new LedgerPostingService(db.accounts(), ledger, JOB_DATE), db.unitOfWork(), JOB_DATE).run(WEEK);
    }

    /**
     * 1: 40 * 25 = 1000.00 + 5 * 25 * 1.5 = 187.50 -> 1187.50; tax 140 + 187.50 * 0.40 = 215.00; net 972.50.
     * 2: 52000.26 / 52 = 1000.005 -> 1000.01; tax 140 + 0.004 -> 140.00; net 860.01.
     * 3: status L -> E.   4: 37.5 * 7.50 = 281.25; no tax; net 281.25.   5: unknown -> E.
     * Gross 1187.50 + 1000.01 + 281.25 = 2468.76; tax 355.00; net 972.50 + 860.01 + 281.25 = 2113.76.
     */
    private void assertAllRowsOfAFinishedWeek() {
        assertEquals(List.of(new Employee(1, "ANNA", "HR", dec("25.00"), "A", "H", dec("0.00")),
                new Employee(2, "BEN", "IT", dec("0.00"), "A", "S", dec("52000.26")),
                new Employee(3, "CARA", "IT", dec("10.00"), "L", "H", dec("0.00")),
                new Employee(4, "DAN", "HR", dec("7.50"), "A", "H", dec("0.00"))), db.allEmployees());
        assertEquals(List.of(new AuditRecord(1, dec("0.00"), dec("0.00"), TODAY, "PAYRATE", "PAYCLERK")),
                db.allAuditLog());
        assertEquals(List.of(card(1, WEEK - 1, "40.00", "0.00", "P"), card(1, WEEK, "40.00", "5.00", "P"),
                card(2, WEEK, "0.00", "0.00", "P"), card(3, WEEK, "40.00", "0.00", "E"),
                card(4, WEEK, "37.50", "0.00", "P"), card(5, WEEK, "40.00", "0.00", "E"),
                card(4, WEEK + 1, "40.00", "0.00", "A")), db.allTimeCards());
        assertEquals(List.of(pay(1, WEEK, "1187.50", "215.00", "972.50"), pay(2, WEEK, "1000.01", "140.00", "860.01"),
                pay(4, WEEK, "281.25", "0.00", "281.25")), db.allPayHistory());
        assertEquals(List.of(posting(600000, "2468.76"), posting(230000, "-355.00"), posting(100000, "-2113.76")),
                db.allLedger());
    }

    @Test
    public void fromEmployeeChangeToLedger() {
        maintainEmployees();
        calculate(db.timeCards());
        PayRegisterReport report = register(db.ledger());

        assertEquals(new PayRegisterReport(JOB_DATE, List.of(
                new PayRegisterLine(1, "ANNA", dec("1187.50"), dec("215.00"), dec("972.50")),
                new PayRegisterLine(2, "BEN", dec("1000.01"), dec("140.00"), dec("860.01")),
                new PayRegisterLine(4, "DAN", dec("281.25"), dec("0.00"), dec("281.25"))),
                new PayRegisterTotals(dec("2468.76"), dec("355.00"), dec("2113.76"))), report);
        assertAllRowsOfAFinishedWeek();
    }

    /** Stops in PAYCALC at employee 2 and in PAYREG at the last posting; after a restart the result is the same. */
    @Test
    public void stoppedHalfwayLeavesNothingHalfDoneAndCanBeRestarted() {
        maintainEmployees();
        assertThrows(InjectedFailure.class,
                () -> calculate(InjectedFailure.onCardOf(2, Moment.BEFORE_THE_WRITE, db.timeCards())));
        assertEquals(List.of(pay(1, WEEK, "1187.50", "215.00", "972.50")), db.allPayHistory());
        assertEquals(List.of("P", "P", "A", "A", "A", "A", "A"),
                db.allTimeCards().stream().map(TimeCard::status).toList());
        assertEquals(List.of(), db.allLedger());

        calculate(db.timeCards());
        assertThrows(InjectedFailure.class,
                () -> register(InjectedFailure.onPosting(3, Moment.BEFORE_THE_WRITE, db.ledger())));
        assertEquals(List.of(), db.allLedger());

        register(db.ledger());
        assertAllRowsOfAFinishedWeek();
    }
}
